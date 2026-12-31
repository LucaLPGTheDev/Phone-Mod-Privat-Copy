package dev.lucalpg.phonemod.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class PhoneGalleryScreen extends Screen {
    private final List<String> pictures = new ArrayList<>();
    private String status = "Pictures saved by the phone camera will appear here.";

    public PhoneGalleryScreen() {
        super(Text.literal("Gallery"));
        loadPictures();
    }

    public static Path getGalleryDirectory() {
        return FabricLoader.getInstance().getConfigDir().resolve("phonemod").resolve("gallery");
    }

    private void loadPictures() {
        Path directory = getGalleryDirectory();
        try {
            Files.createDirectories(directory);
            try (Stream<Path> files = Files.list(directory)) {
                files.filter(Files::isRegularFile)
                        .filter(path -> {
                            String name = path.getFileName().toString().toLowerCase();
                            return name.endsWith(".png") || name.endsWith(".jpg")
                                    || name.endsWith(".jpeg") || name.endsWith(".webp");
                        })
                        .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                        .forEach(path -> pictures.add(path.getFileName().toString()));
            }
            status = pictures.isEmpty() ? "No pictures yet. Your saved photos will show here."
                    : pictures.size() + " picture(s) stored on this device.";
        } catch (IOException exception) {
            status = "Could not read the gallery folder.";
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xA8000000);
        int panelWidth = Math.min(520, width - 32);
        int panelHeight = Math.min(360, height - 32);
        int x = (width - panelWidth) / 2;
        int y = (height - panelHeight) / 2;
        context.fill(x, y, x + panelWidth, y + panelHeight, 0xFF111722);
        context.fill(x, y, x + panelWidth, y + 38, 0xFF1D2736);
        context.drawTextWithShadow(textRenderer, Text.literal("Gallery"), x + 16, y + 14, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.literal(status), x + 16, y + 54, 0xFFB8C5D8);
        context.drawTextWithShadow(textRenderer, Text.literal("Stored in: config/phonemod/gallery"),
                x + 16, y + 74, 0xFF8195B3);
        int rowY = y + 106;
        for (int i = 0; i < Math.min(pictures.size(), (panelHeight - 124) / 22); i++) {
            context.fill(x + 12, rowY - 3, x + panelWidth - 12, rowY + 17, 0xFF202B3A);
            context.drawTextWithShadow(textRenderer, Text.literal(pictures.get(i)),
                    x + 20, rowY + 3, 0xFFE7EDF7);
            rowY += 24;
        }
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Press ESC to go back"),
                width / 2, y + panelHeight - 20, 0xFF77849B);
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}
