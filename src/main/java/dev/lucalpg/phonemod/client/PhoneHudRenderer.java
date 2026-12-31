package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class PhoneHudRenderer {
    private PhoneHudRenderer() {
    }

    public static void render(DrawContext context, MinecraftClient client, float progress) {
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        int phoneWidth = 112;
        int phoneHeight = 204;
        int margin = 18;
        int x = screenWidth - phoneWidth - margin;
        int hiddenY = screenHeight + phoneHeight;
        int shownY = screenHeight - phoneHeight - margin;
        int y = (int) (hiddenY + (shownY - hiddenY) * progress);

        // Outer body and screen. The phone is a HUD visual, never an item or held stack.
        context.fill(x - 3, y - 3, x + phoneWidth + 3, y + phoneHeight + 3, 0xFF777777);
        context.fill(x, y, x + phoneWidth, y + phoneHeight, 0xFF08090D);
        context.fill(x + 5, y + 7, x + phoneWidth - 5, y + phoneHeight - 7, 0xFF171A22);
        context.fill(x + 39, y + 3, x + 73, y + 5, 0xFF555966);

        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Phone"), x + phoneWidth / 2, y + 17, 0xFFFFFFFF);

        int cardTop = y + 39;
        drawApp(context, client, x + 12, cardTop, "Messages", 0xFF2768C9);
        drawApp(context, client, x + 12, cardTop + 35, "Friends", 0xFF259B63);
        drawApp(context, client, x + 12, cardTop + 70, "Settings", 0xFF555B6B);

        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(client.player.getName().getString()),
                x + phoneWidth / 2, y + phoneHeight - 23, 0xFFB8C2D8);
    }

    private static void drawApp(DrawContext context, MinecraftClient client, int x, int y, String name, int color) {
        context.fill(x, y, x + 88, y + 27, 0xFF292E3A);
        context.fill(x + 5, y + 5, x + 22, y + 22, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(name), x + 29, y + 9, 0xFFFFFFFF);
    }
}
