package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderPipelines;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pixel-perfect circular Minecraft skin portraits. Each of the 64 source pixels
 * is drawn as a nearest-neighbour block and omitted when its centre falls
 * outside the circular mask. The cached texture identifier remains usable for
 * friends after they leave the server.
 */
public final class PhoneAvatarRenderer {
    private static final Map<UUID, Identifier> SKIN_CACHE = new ConcurrentHashMap<>();
    private static final Identifier STEVE = Identifier.ofVanilla("textures/entity/player/wide/steve.png");
    private static final Identifier ALEX = Identifier.ofVanilla("textures/entity/player/slim/alex.png");

    private PhoneAvatarRenderer() {}

    public static void drawHeadCircle(DrawContext ctx, UUID uuid,
                                      int centerX, int centerY, int diameter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (uuid == null || diameter < 8) return;

        PlayerListEntry entry = client.getNetworkHandler() == null
                ? null : client.getNetworkHandler().getPlayerListEntry(uuid);
        boolean online = entry != null;
        Identifier skin = SKIN_CACHE.get(uuid);

        if (online) {
            skin = entry.getSkinTextures().texture();
            SKIN_CACHE.put(uuid, skin);
        }
        if (skin == null) {
            // Deterministic fallback while the player's actual skin is unavailable.
            skin = STEVE;
        }

        int left = centerX - diameter / 2;
        int top = centerY - diameter / 2;
        float scale = diameter / 8.0F;
        float radius = diameter / 2.0F;

        // Draw base face (8,8)-(16,16), then the hat overlay (40,8)-(48,16).
        drawCircularLayer(ctx, skin, left, top, diameter, radius, scale, 8, 8);
        drawCircularLayer(ctx, skin, left, top, diameter, radius, scale, 40, 8);

        // Crisp 1px ring plus a small connection-status dot.
        drawRing(ctx, centerX, centerY, radius, diameter >= 48 ? 2 : 1, 0xFF20232B);
        int dot = Math.max(5, diameter / 5);
        int dx = left + diameter - dot / 2;
        int dy = top + diameter - dot / 2;
        ctx.fill(dx - 1, dy - 1, dx + dot + 1, dy + dot + 1, 0xFFFFFFFF);
        ctx.fill(dx, dy, dx + dot, dy + dot, online ? 0xFF32C76A : 0xFF858B94);
    }

    private static void drawCircularLayer(DrawContext ctx, Identifier skin,
                                          int left, int top, int diameter,
                                          float radius, float scale, int u0, int v0) {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                float px = (col + 0.5F) * scale - radius;
                float py = (row + 0.5F) * scale - radius;
                if (px * px + py * py > radius * radius) continue;

                int x = left + Math.round(col * scale);
                int y = top + Math.round(row * scale);
                int nextX = left + Math.round((col + 1) * scale);
                int nextY = top + Math.round((row + 1) * scale);
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, skin,
                        x, y, nextX - x, nextY - y,
                        u0 + col, v0 + row, 1, 1, 64, 64);
            }
        }
    }

    private static void drawRing(DrawContext ctx, int cx, int cy,
                                 float radius, int thickness, int color) {
        int outer = (int) Math.ceil(radius);
        int inner = Math.max(0, outer - thickness);
        for (int y = -outer; y <= outer; y++) {
            for (int x = -outer; x <= outer; x++) {
                int d2 = x * x + y * y;
                if (d2 <= outer * outer && d2 >= inner * inner) {
                    ctx.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, color);
                }
            }
        }
    }
}
