package dev.lucalpg.phonemod;

import dev.lucalpg.phonemod.network.PhoneMessagePackets;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PhoneMessagesService {
    private static final int MAX_MESSAGES = 5000;
    private static final List<StoredMessage> MESSAGES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_SEND = new HashMap<>();
    private static final Map<UUID, Long> LAST_TYPING = new HashMap<>();
    private static Path storageFile;

    private record StoredMessage(UUID sender, UUID recipient, String senderName,
                                 String text, long timestamp, long readAt) {
        StoredMessage markRead(long time) {
            return new StoredMessage(sender, recipient, senderName, text, timestamp, time);
        }
    }

    private PhoneMessagesService() {}

    public static void initialize() {
        PayloadTypeRegistry.playC2S().register(PhoneMessagePackets.Request.ID, PhoneMessagePackets.Request.CODEC);
        PayloadTypeRegistry.playS2C().register(PhoneMessagePackets.Sync.ID, PhoneMessagePackets.Sync.CODEC);

        ServerLifecycleEvents.SERVER_STARTED.register(PhoneMessagesService::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> save(server));

        ServerPlayNetworking.registerGlobalReceiver(PhoneMessagePackets.Request.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            switch (payload.action()) {
                case 0 -> sendRoster(context.server(), player);
                case 1 -> sendMessage(context.server(), player, payload.targetUuid(), payload.text());
                case 2 -> sendHistory(context.server(), player, payload.targetUuid());
                case 3 -> sendTyping(context.server(), player, payload.targetUuid());
                default -> { }
            }
        });
    }

    private static void sendRoster(MinecraftServer server, ServerPlayerEntity viewer) {
        ServerPlayNetworking.send(viewer, new PhoneMessagePackets.Sync(6, "", "", "", "", 0L, 0L));
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getUuid().equals(viewer.getUuid())) continue;
            ServerPlayNetworking.send(viewer, new PhoneMessagePackets.Sync(0,
                    player.getUuidAsString(), "", player.getName().getString(), "", 0L, 0L));
        }
    }

    private static void sendMessage(MinecraftServer server, ServerPlayerEntity sender,
                                    String targetText, String rawText) {
        UUID targetId;
        try { targetId = UUID.fromString(targetText); }
        catch (RuntimeException exception) { return; }

        String text = rawText == null ? "" : rawText.strip();
        text = text.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "");
        if (text.isBlank() || text.codePointCount(0, text.length()) > 256) return;

        long now = System.currentTimeMillis();
        long last = LAST_SEND.getOrDefault(sender.getUuid(), 0L);
        if (now - last < 450L) return;
        LAST_SEND.put(sender.getUuid(), now);

        ServerPlayerEntity recipient = server.getPlayerManager().getPlayer(targetId);
        if (recipient == null || recipient.getUuid().equals(sender.getUuid())) return;

        StoredMessage message = new StoredMessage(sender.getUuid(), targetId,
                sender.getName().getString(), text, now, 0L);
        MESSAGES.add(message);
        while (MESSAGES.size() > MAX_MESSAGES) MESSAGES.remove(0);
        if (!save(server)) {
            MESSAGES.remove(message);
            return;
        }

        PhoneMessagePackets.Sync packet = new PhoneMessagePackets.Sync(2,
                sender.getUuidAsString(), targetId.toString(), sender.getGameProfile().getName(),
                text, now, 0L);
        ServerPlayNetworking.send(sender, packet);
        ServerPlayNetworking.send(recipient, packet);
    }

    private static void sendHistory(MinecraftServer server, ServerPlayerEntity viewer, String otherText) {
        UUID other;
        try { other = UUID.fromString(otherText); }
        catch (RuntimeException exception) { return; }

        ServerPlayNetworking.send(viewer, new PhoneMessagePackets.Sync(1,
                other.toString(), "", "", "", 0L, 0L));

        long now = System.currentTimeMillis();
        List<StoredMessage> updates = new ArrayList<>();
        for (int i = 0; i < MESSAGES.size(); i++) {
            StoredMessage message = MESSAGES.get(i);
            boolean belongs = (message.sender().equals(viewer.getUuid()) && message.recipient().equals(other))
                    || (message.sender().equals(other) && message.recipient().equals(viewer.getUuid()));
            if (!belongs) continue;

            if (message.recipient().equals(viewer.getUuid()) && message.readAt() == 0L) {
                StoredMessage updated = message.markRead(now);
                MESSAGES.set(i, updated);
                updates.add(updated);
                message = updated;
            }
            ServerPlayNetworking.send(viewer, toPacket(message));
        }

        if (!updates.isEmpty()) {
            save(server);
            ServerPlayerEntity sender = server.getPlayerManager().getPlayer(other);
            if (sender != null) {
                for (StoredMessage message : updates) ServerPlayNetworking.send(sender, toPacket(message));
            }
        }
        ServerPlayNetworking.send(viewer, new PhoneMessagePackets.Sync(5,
                other.toString(), "", "", "", 0L, 0L));
    }

    private static void sendTyping(MinecraftServer server, ServerPlayerEntity sender, String targetText) {
        UUID target;
        try { target = UUID.fromString(targetText); }
        catch (RuntimeException exception) { return; }
        long now = System.currentTimeMillis();
        long last = LAST_TYPING.getOrDefault(sender.getUuid(), 0L);
        if (now - last < 650L) return;
        LAST_TYPING.put(sender.getUuid(), now);
        ServerPlayerEntity recipient = server.getPlayerManager().getPlayer(target);
        if (recipient == null || recipient.getUuid().equals(sender.getUuid())) return;
        ServerPlayNetworking.send(recipient, new PhoneMessagePackets.Sync(4,
                sender.getUuidAsString(), target.toString(), sender.getGameProfile().getName(),
                "", System.currentTimeMillis(), 0L));
    }

    private static PhoneMessagePackets.Sync toPacket(StoredMessage message) {
        return new PhoneMessagePackets.Sync(2, message.sender().toString(),
                message.recipient().toString(), message.senderName(), message.text(),
                message.timestamp(), message.readAt());
    }

    private static void load(MinecraftServer server) {
        MESSAGES.clear();
        storageFile = server.getSavePath(WorldSavePath.ROOT).resolve("phonemod-messages.dat");
        if (!Files.exists(storageFile)) return;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(storageFile)))) {
            int count = Math.min(in.readInt(), MAX_MESSAGES);
            for (int i = 0; i < count; i++) {
                UUID sender = new UUID(in.readLong(), in.readLong());
                UUID recipient = new UUID(in.readLong(), in.readLong());
                String name = in.readUTF();
                String text = in.readUTF();
                long timestamp = in.readLong();
                long readAt = in.readLong();
                MESSAGES.add(new StoredMessage(sender, recipient, name, text, timestamp, readAt));
            }
        } catch (IOException exception) {
            PhoneMod.LOGGER.error("Could not load PhoneMod message history", exception);
            MESSAGES.clear();
        }
    }

    private static boolean save(MinecraftServer server) {
        if (storageFile == null) storageFile = server.getSavePath(WorldSavePath.ROOT).resolve("phonemod-messages.dat");
        try {
            Files.createDirectories(storageFile.getParent());
            Path temporary = storageFile.resolveSibling(storageFile.getFileName() + ".tmp");
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                out.writeInt(MESSAGES.size());
                for (StoredMessage message : MESSAGES) {
                    out.writeLong(message.sender().getMostSignificantBits());
                    out.writeLong(message.sender().getLeastSignificantBits());
                    out.writeLong(message.recipient().getMostSignificantBits());
                    out.writeLong(message.recipient().getLeastSignificantBits());
                    out.writeUTF(message.senderName());
                    out.writeUTF(message.text());
                    out.writeLong(message.timestamp());
                    out.writeLong(message.readAt());
                }
            }
            try {
                Files.move(temporary, storageFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ignored) {
                Files.move(temporary, storageFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            PhoneMod.LOGGER.error("Could not save PhoneMod message history", exception);
            return false;
        }
    }
}