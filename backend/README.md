# PhoneMod shared backend

This is a separate Node.js service. It is not tied to a Minecraft server; a client can use it in multiplayer or singleplayer. Every player connects directly to this service.

## Requirements

- Node.js 20 or newer
- A public hostname and TLS certificate (WSS)
- Persistent disk storage for SQLite

## Run locally

```sh
cd backend
npm install
cp .env.example .env
npm start
```

For a real deployment, configure `TLS_KEY` and `TLS_CERT`, or put the service behind a reverse proxy that terminates TLS and forwards WebSocket upgrades to port 8443. Do not expose an unencrypted WebSocket endpoint to the public internet. Keep the `data/` directory on persistent storage and back up the SQLite database.

Health check: `https://your-host/health`.

## Mojang login protocol

1. Client opens WSS and sends `{"type":"auth.begin","username":"PlayerName"}`.
2. Backend returns `{"type":"auth.challenge","serverId":"..."}`.
3. Client calls Minecraft's session service `joinServer(profile, accessToken, serverId)` locally. The access token is never sent to this backend.
4. Client sends `{"type":"auth.finish","serverId":"..."}`.
5. Backend calls Mojang `hasJoined` and trusts only the returned verified UUID/name.

The backend never accepts a UUID supplied by an unauthenticated client and never receives the access token.

## Current message protocol

After `auth.ok`:
- `friends.list`
- `friends.add` with `token`
- `friends.accept` with the requester's verified `uuid`
- `friends.remove` / `friends.block` with `uuid`
- `message.send` with `to` and `body`
- `message.history` with `with`
- `message.typing` with `to`
- `location.share` with `to,x,y,z,dimension`
- `call.signal` with `to,signal`

Messages are saved in SQLite before the sender receives `message.sent`. Unread messages are delivered after verified login. A chat history request marks delivered messages read and sends receipts to the sender.

## Important implementation boundary

This backend currently implements verified login, friend requests/acceptance, blocks/removal, cross-server message storage/delivery, read receipts, typing relay, location relay, and call signaling. It does **not** relay live voice/video media. WebRTC media requires a separately configured TURN relay for reliable cross-network connectivity; the WebSocket backend should carry signaling only. It also does not yet include BlockTube video upload/feed/comment storage.

The Minecraft client still needs its direct WSS adapter and local call/media integration before these backend routes are usable from the in-game UI. The older server-local message packets must be bypassed/removed in that client integration. Do not treat this backend commit as a completed in-game cross-server test.
