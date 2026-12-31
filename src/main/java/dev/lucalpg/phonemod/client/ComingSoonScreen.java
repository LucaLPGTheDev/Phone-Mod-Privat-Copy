package dev.lucalpg.phonemod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class ComingSoonScreen extends Screen {
    private final String appName;

    public ComingSoonScreen(String appName) {
        super(Text.literal(appName));
        this.appName = appName;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xA8000000);
        int panelWidth = Math.min(360, width - 32);
        int panelHeight = 190;
        int x = (width - panelWidth) / 2;
        int y = (height - panelHeight) / 2;
        context.fill(x, y, x + panelWidth, y + panelHeight, 0xFF111722);
        context.fill(x, y, x + panelWidth, y + 34, 0xFF1D2736);
        context.drawTextWithShadow(textRenderer, Text.literal(appName), x + 14, y + 13, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("COMING SOON"),
                width / 2, y + 72, 0xFF82B7FF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("This app is not ready yet."),
                width / 2, y + 101, 0xFFDCE4F2);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("We are still working on it."),
                width / 2, y + 119, 0xFF9BAAC5);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Press ESC to go back"),
                width / 2, y + 158, 0xFF77849B);
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}
