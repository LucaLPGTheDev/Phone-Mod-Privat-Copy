package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class PhoneHudRenderer {
    private PhoneHudRenderer() {}

    public static void render(DrawContext context, MinecraftClient client, float progress) {
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();
        int pw = 174, ph = 292, margin = 24;
        int x = sw - pw - margin;
        int hiddenY = sh + ph;
        int shownY = sh - ph - margin;
        int y = (int) (hiddenY + (shownY - hiddenY) * progress);

        context.fill(x - 4, y - 4, x + pw + 4, y + ph + 4, 0xFF08090D);
        context.fill(x, y, x + pw, y + ph, 0xFFF9FAFC);
        context.fill(x + 62, y + 5, x + 112, y + 8, 0xFF252832);
        context.drawTextWithShadow(client.textRenderer, Text.literal(PhoneTimeSettings.now()),
                x + 12, y + 16, 0xFF20232A);
        context.drawTextWithShadow(client.textRenderer, Text.literal("Phone"),
                x + 12, y + 39, 0xFF161A22);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal(client.player.getName().getString()),
                x + 12, y + 57, 0xFF505866);
        context.fill(x + 8, y + 76, x + pw - 8, y + ph - 30, 0xFFFFFFFF);

        // Message bubbles use local time only; there are deliberately no sent/read checkmarks.
        bubble(context, client, x + 16, y + 94, 58, "hey", false);
        bubble(context, client, x + 54, y + 128, 104, "what's up?", true);
        bubble(context, client, x + 16, y + 162, 80, "playing MC", false);

        String typingName = PhoneTypingState.firstTypingPlayer();
        if (typingName != null) {
            context.fill(x + 16, y + 205, x + 82, y + 233, 0xFFE9EBEF);
            context.drawTextWithShadow(client.textRenderer, Text.literal(typingName),
                    x + 18, y + 192, 0xFF737B88);
            drawTypingDots(context, x + 30, y + 215);
        }

        context.drawTextWithShadow(client.textRenderer,
                Text.literal(PhoneTimeSettings.now()),
                x + pw - 48, y + ph - 22, 0xFF8A909B);
        context.fill(x + 52, y + ph - 9, x + 122, y + ph - 6, 0xFF17191E);
    }

    private static void bubble(DrawContext context, MinecraftClient client,
                               int x, int y, int width, String message, boolean outgoing) {
        int color = outgoing ? 0xFF2588E8 : 0xFFE9EBEF;
        context.fill(x, y, x + width, y + 25, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(message),
                x + 8, y + 8, outgoing ? 0xFFFFFFFF : 0xFF252A33);
    }

    private static void drawTypingDots(DrawContext context, int x, int y) {
        // Three circles pulse in sequence to mimic a live chat typing indicator.
        long phase = System.currentTimeMillis() / 170L;
        for (int i = 0; i < 3; i++) {
            double pulse = (Math.sin((phase + i) * 0.8) + 1.0) / 2.0;
            int radius = 2 + (int) Math.round(pulse * 2.0);
            int cx = x + i * 13;
            int cy = y + 2 - radius / 2;
            context.fill(cx - radius, cy - radius, cx + radius + 1, cy + radius + 1, 0xFF69717D);
        }
    }
}
