package dev.lucalpg.phonemod.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class PhoneMessagePackets {
    private PhoneMessagePackets() {}

    public record Request(int action, String targetUuid, String text) implements CustomPayload {
        public static final Id<Request> ID = new Id<>(Identifier.of("phonemod", "message_request"));
        public static final PacketCodec<RegistryByteBuf, Request> CODEC =
                PacketCodec.of(Request::write, Request::new);

        private Request(RegistryByteBuf buf) {
            this(buf.readVarInt(), buf.readString(64), buf.readString(512));
        }

        private void write(RegistryByteBuf buf) {
            buf.writeVarInt(action);
            buf.writeString(targetUuid, 64);
            buf.writeString(text, 512);
        }

        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Sync(int kind, String playerUuid, String otherUuid, String playerName,
                       String text, long timestamp, long readAt) implements CustomPayload {
        public static final Id<Sync> ID = new Id<>(Identifier.of("phonemod", "message_sync"));
        public static final PacketCodec<RegistryByteBuf, Sync> CODEC =
                PacketCodec.of(Sync::write, Sync::new);

        private Sync(RegistryByteBuf buf) {
            this(buf.readVarInt(), buf.readString(64), buf.readString(64),
                    buf.readString(64), buf.readString(512), buf.readLong(), buf.readLong());
        }

        private void write(RegistryByteBuf buf) {
            buf.writeVarInt(kind);
            buf.writeString(playerUuid, 64);
            buf.writeString(otherUuid, 64);
            buf.writeString(playerName, 64);
            buf.writeString(text, 512);
            buf.writeLong(timestamp);
            buf.writeLong(readAt);
        }

        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
}