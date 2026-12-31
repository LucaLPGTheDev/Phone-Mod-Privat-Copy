package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/**
 * Client presentation/state for incoming calls.
 * A networking service must invoke receiveIncomingCall when a call packet arrives.
 */
public final class PhoneCalls {
    private static final long RING_WINDOW_MS = 15_000L;
    private static final long WAIT_WINDOW_MS = 120_000L;
    private static final Identifier RING_SOUND_ID = Identifier.of("phonemod", "discord_call");
    private static PositionedSoundInstance ringtone;

    private static String caller = "";
    private static long receivedAt;
    private static boolean incoming;
    private static boolean inCall;

    private PhoneCalls() {}

    /** Invoke on the client thread when the phone service delivers an incoming-call packet. */
    public static void receiveIncomingCall(String callerName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> receiveIncomingCall(callerName));
            return;
        }
        if (incoming || inCall) return;
        caller = callerName == null || callerName.isBlank() ? "Unknown caller" : callerName;
        receivedAt = System.currentTimeMillis();
        incoming = true;
        inCall = false;
        startRingtone(client);
    }

    public static void tick() {
        if (!incoming) return;
        long elapsed = System.currentTimeMillis() - receivedAt;
        if (elapsed >= RING_WINDOW_MS) stopRingtone();
        if (elapsed >= WAIT_WINDOW_MS) endCall();
    }

    private static void startRingtone(MinecraftClient client) {
        stopRingtone();
        ringtone = new PositionedSoundInstance(
                RING_SOUND_ID,
                SoundCategory.MASTER,
                1.0F,
                1.13F,
                Random.create(),
                true,
                0,
                SoundInstance.AttenuationType.NONE,
                0.0D,
                0.0D,
                0.0D,
                true
        );
        client.getSoundManager().play(ringtone);
    }

    private static void stopRingtone() {
        if (ringtone == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) client.getSoundManager().stop(ringtone);
        ringtone = null;
    }

    public static void handleClick(int mouseX, int mouseY, int screenWidth) {
        if (!incoming && !inCall) return;
        int width = Math.min(320, screenWidth - 24);
        int x = (screenWidth - width) / 2;
        int y = 12;
        if (mouseY < y + 88 || mouseY > y + 118) return;
        if (inCall) {
            if (mouseX >= x + 70 && mouseX <= x + width - 70) endCall();
        } else if (mouseX >= x + 12 && mouseX <= x + width / 2 - 6) {
            accept();
        } else if (mouseX >= x + width / 2 + 6 && mouseX <= x + width - 12) {
            decline();
        }
    }

    public static void accept() {
        if (!incoming) return;
        stopRingtone();
        incoming = false;
        inCall = true;
    }

    public static void decline() {
        endCall();
    }

    public static void endCall() {
        stopRingtone();
        incoming = false;
        inCall = false;
        caller = "";
        receivedAt = 0L;
    }

    public static boolean isIncoming() { return incoming; }
    public static boolean isInCall() { return inCall; }
    public static String getCaller() { return caller; }

    public static void render(DrawContext context, MinecraftClient client) {
        if (!incoming && !inCall) return;
        int screenWidth = client.getWindow().getScaledWidth();
        int width = Math.min(320, screenWidth - 24);
        int x = (screenWidth - width) / 2;
        int y = 12;
        context.fill(x, y, x + width, y + 126, 0xF0181D29);
        context.fill(x, y, x + width, y + 3, 0xFF5C91F0);

        if (incoming) {
            long elapsed = System.currentTimeMillis() - receivedAt;
            long remaining = Math.max(0L, (WAIT_WINDOW_MS - elapsed + 999L) / 1000L);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("INCOMING CALL"),
                    screenWidth / 2, y + 13, 0xFF9FC4FF);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal(caller),
                    screenWidth / 2, y + 33, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(client.textRenderer,
                    Text.literal("Caller waiting: " + remaining + "s"),
                    screenWidth / 2, y + 53, 0xFFB8C2D8);
            context.fill(x + 12, y + 88, x + width / 2 - 6, y + 118, 0xFF218B55);
            context.fill(x + width / 2 + 6, y + 88, x + width - 12, y + 118, 0xFF9A3944);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Accept"),
                    x + width / 4, y + 98, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Decline"),
                    x + width * 3 / 4, y + 98, 0xFFFFFFFF);
        } else {
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("CALL CONNECTED"),
                    screenWidth / 2, y + 20, 0xFF8EE0AC);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Talking to " + caller),
                    screenWidth / 2, y + 44, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Voice chat is not connected yet"),
                    screenWidth / 2, y + 70, 0xFFB8C2D8);
            context.fill(x + 70, y + 88, x + width - 70, y + 118, 0xFF9A3944);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("End call"),
                    screenWidth / 2, y + 98, 0xFFFFFFFF);
        }
    }
}
