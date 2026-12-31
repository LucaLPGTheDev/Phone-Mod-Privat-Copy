import https from "node:https";
import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import Database from "better-sqlite3";
import { WebSocketServer, WebSocket } from "ws";

const here = path.dirname(fileURLToPath(import.meta.url));
const port = Number(process.env.PORT || 8443);
const host = process.env.HOST || "0.0.0.0";
const dbPath = process.env.DATABASE_PATH || path.join(here, "data", "phonemod.sqlite");
const maxMessageChars = Math.min(4000, Math.max(1, Number(process.env.MAX_MESSAGE_CHARS || 2000)));
fs.mkdirSync(path.dirname(path.resolve(dbPath)), { recursive: true });

const db = new Database(dbPath);
db.pragma("journal_mode = WAL");
db.pragma("foreign_keys = ON");
db.exec(`
CREATE TABLE IF NOT EXISTS users (
  uuid TEXT PRIMARY KEY, username TEXT NOT NULL, friend_token_hash TEXT NOT NULL,
  created_at INTEGER NOT NULL, last_seen INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS friendships (
  a TEXT NOT NULL REFERENCES users(uuid), b TEXT NOT NULL REFERENCES users(uuid),
  state TEXT NOT NULL CHECK(state IN ('pending','accepted','blocked')),
  requested_by TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(a,b)
);
CREATE TABLE IF NOT EXISTS messages (
  id TEXT PRIMARY KEY, sender TEXT NOT NULL REFERENCES users(uuid),
  recipient TEXT NOT NULL REFERENCES users(uuid), body TEXT NOT NULL,
  created_at INTEGER NOT NULL, read_at INTEGER
);
CREATE INDEX IF NOT EXISTS messages_inbox ON messages(recipient, read_at, created_at);
CREATE TABLE IF NOT EXISTS blocks (
  owner TEXT NOT NULL REFERENCES users(uuid), blocked TEXT NOT NULL REFERENCES users(uuid),
  created_at INTEGER NOT NULL, PRIMARY KEY(owner,blocked)
);
`);

const online = new Map(); // verified UUID -> WebSocket
const challenges = new Map(); // random serverId -> expiry
const rate = new Map();
const now = () => Date.now();
const uuidOk = value => typeof value === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value);
const randomToken = bytes => crypto.randomBytes(bytes).toString("base64url");
const tokenHash = value => crypto.createHash("sha256").update(value).digest("hex");
const safeText = (value, limit) => typeof value === "string" ? value.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, "").trim().slice(0, limit) : "";

const statements = {
 user: db.prepare("SELECT * FROM users WHERE uuid=?"),
 upsertUser: db.prepare("INSERT INTO users(uuid,username,friend_token_hash,created_at,last_seen) VALUES(?,?,?,?,?) ON CONFLICT(uuid) DO UPDATE SET username=excluded.username,last_seen=excluded.last_seen"),
 updateSeen: db.prepare("UPDATE users SET last_seen=?,username=? WHERE uuid=?"),
 token: db.prepare("SELECT uuid FROM users WHERE friend_token_hash=?"),
 addUser: db.prepare("INSERT INTO users(uuid,username,friend_token_hash,created_at,last_seen) VALUES(?,?,?,?,?)"),
 friendship: db.prepare("SELECT * FROM friendships WHERE a=? AND b=?"),
 requestFriend: db.prepare("INSERT INTO friendships(a,b,state,requested_by,updated_at) VALUES(?,?,'pending',?,?) ON CONFLICT(a,b) DO UPDATE SET state='pending',requested_by=excluded.requested_by,updated_at=excluded.updated_at"),
 acceptFriend: db.prepare("UPDATE friendships SET state='accepted',updated_at=? WHERE a=? AND b=? AND state='pending'"),
 removeFriend: db.prepare("DELETE FROM friendships WHERE (a=? AND b=?) OR (a=? AND b=?)"),
 isFriend: db.prepare("SELECT 1 FROM friendships WHERE ((a=? AND b=?) OR (a=? AND b=?)) AND state='accepted'"),
 blocked: db.prepare("SELECT 1 FROM blocks WHERE (owner=? AND blocked=?) OR (owner=? AND blocked=?)"),
 insertMessage: db.prepare("INSERT INTO messages(id,sender,recipient,body,created_at,read_at) VALUES(?,?,?,?,?,NULL)"),
 history: db.prepare("SELECT id,sender,recipient,body,created_at,read_at FROM messages WHERE (sender=? AND recipient=?) OR (sender=? AND recipient=?) ORDER BY created_at DESC LIMIT 100"),
 unread: db.prepare("SELECT id,sender,recipient,body,created_at,read_at FROM messages WHERE recipient=? AND read_at IS NULL ORDER BY created_at ASC LIMIT 100"),
 markRead: db.prepare("UPDATE messages SET read_at=? WHERE id=? AND recipient=? AND read_at IS NULL"),
 pendingRequests: db.prepare("SELECT f.requested_by,u.username FROM friendships f JOIN users u ON u.uuid=f.requested_by WHERE f.state='pending' AND (f.a=? OR f.b=?)"),
};

function send(ws, data) {
 if (ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(data));
}
function push(uuid, data) { const ws = online.get(uuid); if (ws) send(ws, data); }
function allowed(uuid, action, interval, burst = 1) {
 const key = uuid + ":" + action, t = now(), old = rate.get(key) || [];
 const recent = old.filter(x => t - x < interval);
 if (recent.length >= burst) { rate.set(key, recent); return false; }
 recent.push(t); rate.set(key, recent); return true;
}
function pair(a,b) { return a < b ? [a,b] : [b,a]; }
function friends(a,b) {
 return !!statements.isFriend.get(a,b,b,a) && !statements.blocked.get(a,b,b,a);
}
function profile(uuid) {
 const row = statements.user.get(uuid);
 return row ? { uuid: row.uuid, username: row.username, online: online.has(row.uuid) } : null;
}
function deliverMessage(row) {
 const payload = { type:"message", id:row.id, sender:row.sender, recipient:row.recipient, body:row.body, createdAt:row.created_at, readAt:row.read_at };
 push(row.sender, payload); push(row.recipient, payload);
}
function fail(ws, code, message) { send(ws,{type:"error",code,message}); }

async function verifySession(username, serverId) {
 const url = new URL("https://sessionserver.mojang.com/session/minecraft/hasJoined");
 url.searchParams.set("username", username);
 url.searchParams.set("serverId", serverId);
 const response = await fetch(url, { signal: AbortSignal.timeout(8000) });
 if (response.status === 204 || response.status === 404) return null;
 if (!response.ok) throw new Error("Mojang session verification unavailable");
 return response.json();
}

function handle(ws, msg) {
 if (!msg || typeof msg !== "object" || Array.isArray(msg)) return fail(ws,"BAD_REQUEST","Invalid request.");
 const uuid = ws.verifiedUuid;
 if (!uuid) return fail(ws,"NOT_AUTHENTICATED","Complete Mojang session verification first.");
 switch (msg.type) {
  case "friends.token.rotate": {
   if (!allowed(uuid,"friend.token",60000,3)) return fail(ws,"RATE_LIMIT","Wait before rotating your friend token.");
   const token=randomToken(32);
   db.prepare("UPDATE users SET friend_token_hash=? WHERE uuid=?").run(tokenHash(token),uuid);
   send(ws,{type:"friends.token",token});
   break;
  }\n  case "friends.list": {
   const rows = db.prepare("SELECT CASE WHEN a=? THEN b ELSE a END AS other FROM friendships WHERE state='accepted' AND (a=? OR b=?)").all(uuid,uuid,uuid);
   send(ws,{type:"friends.list",friends:rows.map(r=>profile(r.other)).filter(Boolean)});
   send(ws,{type:"friends.requests",requests:statements.pendingRequests.all(uuid,uuid).map(r=>({uuid:r.requested_by,username:r.username}))});
   break;
  }
  case "friends.add": {
   if (!allowed(uuid,"friend.add",60000,8)) return fail(ws,"RATE_LIMIT","Too many friend requests.");
   const token = safeText(msg.token,128);
   if (token.length < 20) return fail(ws,"BAD_TOKEN","Invalid friend token.");
   const target = statements.token.get(tokenHash(token))?.uuid;
   if (!target || target === uuid) return fail(ws,"BAD_TOKEN","Friend token not found.");
   if (statements.blocked.get(uuid,target,target,uuid)) return fail(ws,"BLOCKED","Friend request unavailable.");
   if (friends(uuid,target)) return fail(ws,"ALREADY_FRIENDS","You are already friends.");
   const [a,b] = pair(uuid,target);
   statements.requestFriend.run(a,b,uuid,now());
   push(target,{type:"friends.incoming",uuid,username:statements.user.get(uuid).username});
   send(ws,{type:"friends.requested",uuid:target});
   break;
  }
  case "friends.accept": {
   const target = String(msg.uuid || "");
   if (!uuidOk(target)) return fail(ws,"BAD_UUID","Invalid player UUID.");
   const [a,b] = pair(uuid,target);
   const request = statements.friendship.get(a,b);
   if (!request || request.state !== "pending" || request.requested_by === uuid) return fail(ws,"NO_REQUEST","No incoming request.");
   statements.acceptFriend.run(now(),a,b);
   push(target,{type:"friends.accepted",uuid,username:statements.user.get(uuid).username});
   send(ws,{type:"friends.accepted",uuid:target,username:statements.user.get(target)?.username || "Player"});
   break;
  }
  case "friends.remove": {
   const target=String(msg.uuid||""); if (!uuidOk(target)) return fail(ws,"BAD_UUID","Invalid player UUID.");
   statements.removeFriend.run(uuid,target,target,uuid);
   push(target,{type:"friends.removed",uuid}); send(ws,{type:"friends.removed",uuid:target}); break;
  }
  case "friends.block": {
   const target=String(msg.uuid||""); if (!uuidOk(target)||target===uuid) return fail(ws,"BAD_UUID","Invalid player UUID.");
   db.prepare("INSERT OR IGNORE INTO blocks(owner,blocked,created_at) VALUES(?,?,?)").run(uuid,target,now());
   statements.removeFriend.run(uuid,target,target,uuid);
   push(target,{type:"friends.removed",uuid}); send(ws,{type:"friends.blocked",uuid:target}); break;
  }
  case "message.send": {
   const target=String(msg.to||""), body=safeText(msg.body,maxMessageChars);
   if (!uuidOk(target)||target===uuid||!body) return fail(ws,"BAD_MESSAGE","Invalid message.");
   if (!allowed(uuid,"message.send",10000,5)) return fail(ws,"RATE_LIMIT","Slow down.");
   if (!friends(uuid,target)) return fail(ws,"NOT_FRIENDS","You can message accepted friends only.");
   const row={id:crypto.randomUUID(),sender:uuid,recipient:target,body,created_at:now(),read_at:null};
   statements.insertMessage.run(row.id,row.sender,row.recipient,row.body,row.created_at);
   deliverMessage(row);
   send(ws,{type:"message.sent",id:row.id,saved:true});
   break;
  }
  case "message.history": {
   const target=String(msg.with||""); if (!uuidOk(target)||!friends(uuid,target)) return fail(ws,"NOT_FRIENDS","Chat unavailable.");
   const rows=statements.history.all(uuid,target,target,uuid).reverse();
   send(ws,{type:"message.history",with:target,messages:rows});
   const t=now();
   for (const row of rows) if (row.recipient===uuid && row.read_at===null) {
    statements.markRead.run(t,row.id,uuid);
    const receipt={type:"message.read",id:row.id,reader:uuid,readAt:t};
    push(row.sender,receipt);
   }
   break;
  }
  case "message.typing": {
   const target=String(msg.to||"");
   if (!uuidOk(target)||!friends(uuid,target)||!allowed(uuid,"typing",1500,1)) return;
   push(target,{type:"message.typing",from:uuid,until:now()+2200}); break;
  }
  case "location.share": {
   const target=String(msg.to||"");
   if (!uuidOk(target)||!friends(uuid,target)||!allowed(uuid,"location",5000,1)) return fail(ws,"RATE_LIMIT","Location sharing limited.");
   const x=Number(msg.x),y=Number(msg.y),z=Number(msg.z),dimension=safeText(msg.dimension,96);
   if (![x,y,z].every(Number.isFinite)||Math.abs(x)>30000000||Math.abs(z)>30000000||Math.abs(y)>4096) return fail(ws,"BAD_LOCATION","Invalid coordinates.");
   push(target,{type:"location.share",from:uuid,x,y,z,dimension,sharedAt:now()}); send(ws,{type:"location.sent",to:target}); break;
  }
  case "call.signal": {
   const target=String(msg.to||"");
   if (!uuidOk(target)||!friends(uuid,target)||!allowed(uuid,"call.signal",1000,12)) return fail(ws,"CALL_UNAVAILABLE","Call request unavailable.");
   const signal=msg.signal;
   if (!signal||typeof signal!=="object"||JSON.stringify(signal).length>12000) return fail(ws,"BAD_SIGNAL","Invalid call signal.");
   push(target,{type:"call.signal",from:uuid,signal}); break;
  }
  default: fail(ws,"UNKNOWN_ACTION","Unknown action.");
 }
}

function createServer() {
 const key=process.env.TLS_KEY, cert=process.env.TLS_CERT;
 if (key && cert) return https.createServer({key:fs.readFileSync(key),cert:fs.readFileSync(cert)},(req,res)=> {
  if(req.url==="/health"){res.writeHead(200,{"content-type":"application/json"});res.end('{"ok":true}');}
  else {res.writeHead(404);res.end();}
 });
 return http.createServer((req,res)=> {
  if(req.url==="/health"){res.writeHead(200,{"content-type":"application/json"});res.end('{"ok":true,"tls":"terminated-by-proxy"}');}
  else {res.writeHead(404);res.end();}
 });
}
const server=createServer();
const wss=new WebSocketServer({server,maxPayload:16384,perMessageDeflate:false});
wss.on("connection",ws=>{
 let authenticated=false;
 ws.on("message",async raw=>{
  let msg; try{msg=JSON.parse(raw.toString());}catch{return fail(ws,"BAD_JSON","Invalid JSON.");}
  if(!authenticated){
   if(msg.type==="auth.begin"){
    const username=safeText(msg.username,16);
    if(!/^[A-Za-z0-9_]{3,16}$/.test(username)) return fail(ws,"BAD_USERNAME","Invalid Minecraft username.");
    const serverId=crypto.randomBytes(20).toString("hex");
    challenges.set(serverId,{username,expires:now()+60000});
    send(ws,{type:"auth.challenge",serverId});
    return;
   }
   if(msg.type==="auth.finish"){
    const serverId=safeText(msg.serverId,64), challenge=challenges.get(serverId);
    challenges.delete(serverId);
    if(!challenge||challenge.expires<now()) return fail(ws,"AUTH_EXPIRED","Login challenge expired.");
    try{
     const verified=await verifySession(challenge.username,serverId);
     if(!verified||verified.name.toLowerCase()!==challenge.username.toLowerCase()||!/^[0-9a-f]{32}$/i.test(verified.id||"")) return fail(ws,"AUTH_FAILED","Mojang could not verify this session.");
     const uuid=verified.id.toLowerCase().replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/,"$1-$2-$3-$4-$5");
     const existing=statements.user.get(uuid);
     let friendToken;
     if(!existing){friendToken=randomToken(32);statements.addUser.run(uuid,verified.name,tokenHash(friendToken),now(),now());}
     else {statements.updateSeen.run(now(),verified.name,uuid);}
     ws.verifiedUuid=uuid;ws.username=verified.name;authenticated=true;
     const previous=online.get(uuid); if(previous&&previous!==ws) previous.close(4001,"Replaced by new session");
     online.set(uuid,ws);
     send(ws,{type:"auth.ok",uuid,username:verified.name,friendToken:friendToken||null,friendTokenRequired:!friendToken});
     const pending=statements.unread.all(uuid); for(const row of pending) send(ws,{type:"message",id:row.id,sender:row.sender,recipient:row.recipient,body:row.body,createdAt:row.created_at,readAt:row.read_at});
     send(ws,{type:"friends.list.requested"});
     return;
    }catch(error){console.error("Session verification error:",error);return fail(ws,"AUTH_UNAVAILABLE","Mojang verification is temporarily unavailable.");}
   }
   return fail(ws,"NOT_AUTHENTICATED","Start login first.");
  }
  handle(ws,msg);
 });
 ws.on("close",()=>{if(ws.verifiedUuid&&online.get(ws.verifiedUuid)===ws){online.delete(ws.verifiedUuid);}});
});
server.listen(port,host,()=>console.log(`PhoneMod backend listening on ${host}:${port}`));
process.on("SIGINT",()=>{wss.close();server.close();db.close();process.exit(0);});
