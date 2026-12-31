package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;

import java.util.UUID;

public final class PhoneAvatarRenderer {
    private PhoneAvatarRenderer() {}

    public static void drawHeadCircle(DrawContext ctx, UUID uuid,
                                      int centerX, int centerY, int diameter) {
        drawHeadCircle(ctx, uuid, centerX, centerY, diameter, 0.0F);
    }

    /** Draw a player skin portrait and, when speakingAlpha > 0, its call speaking ring. */
    public static void drawHeadCircle(DrawContext ctx, UUID uuid,
                                      int centerX, int centerY, int diameter,
                                      float speakingAlpha) {
        if (diameter < 8) return;
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerListEntry entry = uuid == null || client.getNetworkHandler() == null
                ? null : client.getNetworkHandler().getPlayerListEntry(uuid);
        SkinTextures skin = entry == null ? DefaultSkinHelper.getSteve() : entry.getSkinTextures();

        int left = centerX - diameter / 2;
        int top = centerY - diameter / 2;
        PlayerSkinDrawer.draw(ctx, skin, left, top, diameter);

        float alpha = Math.max(0.0F, Math.min(1.0F, speakingAlpha));
        drawRing(ctx, centerX, centerY, diameter / 2.0F + 1.0F, 1, 0xFF20232B);
        if (alpha > 0.005F) {
            int glowAlpha = Math.round(0x4D * alpha);
            int ringAlpha = Math.round(0xFF * alpha);
            drawRing(ctx, centerX, centerY, diameter / 2.0F + 5.0F, 2,
                    (glowAlpha << 24) | 0x003BA55D);
            drawRing(ctx, centerX, centerY, diameter / 2.0F + 2.0F, 3,
                    (ringAlpha << 24) | 0x003BA55D);
        }

        int dot = Math.max(5, diameter / 5);
        int dx = left + diameter - dot / 2;
        int dy = top + diameter - dot / 2;
        ctx.fill(dx - 1, dy - 1, dx + dot + 1, dy + dot + 1, 0xFFFFFFFF);
        ctx.fill(dx, dy, dx + dot, dy + dot, entry != null ? 0xFF32C76A : 0xFF858B94);
    }

    private static void drawRing(DrawContext ctx, int cx, int cy,
                                 float radius, int thickness, int color) {
        int outer = (int) Math.ceil(radius);
        int inner = Math.max(0, outer - thickness);
        for (int y = -outer; y <= outer; y++) {
            for (int x = -outer; x <= outer; x++) {
                int d2 = x * x + y * y;
                if (d2 <= outer * outer && d2 >= inner * inner)
                    ctx.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, color);
            }
        }
    }
}
