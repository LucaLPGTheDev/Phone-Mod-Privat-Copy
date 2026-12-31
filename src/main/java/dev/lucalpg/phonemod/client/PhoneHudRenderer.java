package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class PhoneHudRenderer {
    private static boolean settingsOpen;

    private PhoneHudRenderer() {}

    public static void setSettingsOpen(boolean value) { settingsOpen = value; }

    public static void handleClick(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        int phoneWidth = 112, phoneHeight = 204, margin = 18;
        int x = screenWidth - phoneWidth - margin;
        int y = screenHeight - phoneHeight - margin;
        if (mouseX < x || mouseX > x + phoneWidth || mouseY < y || mouseY > y + phoneHeight) return;
        if (!settingsOpen) {
            if (mouseY >= y + 48 && mouseY <= y + 75) {
                MinecraftClient.getInstance().setScreen(new PhoneMessagesScreen());
            } else if (mouseY >= y + 82 && mouseY <= y + 109) {
                MinecraftClient.getInstance().setScreen(new ComingSoonScreen("Friends"));
            } else if (mouseY >= y + 109 && mouseY <= y + 143) {
                settingsOpen = true;
            } else if (mouseY >= y + 150 && mouseY <= y + 177) {
                MinecraftClient.getInstance().setScreen(new PhoneGalleryScreen());
            }
            return;
        }
        if (mouseY >= y + 30 && mouseY <= y + 65) {
            PhoneTimeSettings.selectCountry(PhoneTimeSettings.getCountryIndex() + 1);
        } else if (mouseY >= y + 72 && mouseY <= y + 112) {
            PhoneTimeSettings.selectZone(PhoneTimeSettings.getZoneIndex() + 1);
        } else if (mouseY >= y + 119 && mouseY <= y + 150) {
            PhoneTimeSettings.set24Hour(!PhoneTimeSettings.is24Hour());
        } else if (mouseY >= y + 160 && mouseY <= y + 190) {
            settingsOpen = false;
        }
    }

    public static void render(DrawContext context, MinecraftClient client, float progress) {
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        int phoneWidth = 112, phoneHeight = 204, margin = 18;
        int x = screenWidth - phoneWidth - margin;
        int hiddenY = screenHeight + phoneHeight;
        int shownY = screenHeight - phoneHeight - margin;
        int y = (int) (hiddenY + (shownY - hiddenY) * progress);

        context.fill(x - 3, y - 3, x + phoneWidth + 3, y + phoneHeight + 3, 0xFF777777);
        context.fill(x, y, x + phoneWidth, y + phoneHeight, 0xFF08090D);
        context.fill(x + 5, y + 7, x + phoneWidth - 5, y + phoneHeight - 7, 0xFF171A22);
        context.fill(x + 39, y + 3, x + 73, y + 5, 0xFF555966);
        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal(PhoneTimeSettings.getCurrentTime()),
                x + phoneWidth / 2, y + 14, 0xFFFFFFFF);

        if (settingsOpen) {
            drawSettings(context, client, x, y);
        } else {
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Phone"),
                    x + phoneWidth / 2, y + 30, 0xFFFFFFFF);
            drawApp(context, client, x + 12, y + 48, "Messages", 0xFF2768C9);
            drawApp(context, client, x + 12, y + 82, "Friends", 0xFF259B63);
            drawApp(context, client, x + 12, y + 116, "Settings", 0xFF555B6B);
            drawApp(context, client, x + 12, y + 150, "Gallery", 0xFF9A5ACB);
            PhoneNotifications.renderPhoneNotice(context, client, x, y);
            context.drawCenteredTextWithShadow(client.textRenderer,
                    Text.literal(client.player.getName().getString()),
                    x + phoneWidth / 2, y + phoneHeight - 13, 0xFFB8C2D8);
        }
        PhoneNotifications.renderBanner(context, client);
    }

    private static void drawSettings(DrawContext context, MinecraftClient client, int x, int y) {
        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Settings"),
                x + 56, y + 30, 0xFFFFFFFF);
        context.drawTextWithShadow(client.textRenderer, Text.literal("Country  >"),
                x + 10, y + 49, 0xFF9BAAC5);
        context.fill(x + 8, y + 61, x + 104, y + 78, 0xFF303747);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(PhoneTimeSettings.getCountries().get(PhoneTimeSettings.getCountryIndex()).name()),
                x + 56, y + 66, 0xFFFFFFFF);
        context.drawTextWithShadow(client.textRenderer, Text.literal("Time zone  >"),
                x + 10, y + 84, 0xFF9BAAC5);
        context.fill(x + 8, y + 96, x + 104, y + 114, 0xFF303747);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(PhoneTimeSettings.getZoneLabel()), x + 56, y + 102, 0xFFFFFFFF);
        context.fill(x + 8, y + 124, x + 104, y + 145, 0xFF303747);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(PhoneTimeSettings.is24Hour() ? "24-hour time  ✓" : "12-hour time  ✓"),
                x + 56, y + 131, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Back"),
                x + 56, y + 169, 0xFFB8C2D8);
        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Tap rows to change"),
                x + 56, y + 185, 0xFF77849B);
    }

    private static void drawApp(DrawContext context, MinecraftClient client, int x, int y,
                                String name, int color) {
        context.fill(x, y, x + 88, y + 27, 0xFF292E3A);
        context.fill(x + 5, y + 5, x + 22, y + 22, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(name), x + 29, y + 9, 0xFFFFFFFF);
    }
}
