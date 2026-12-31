package dev.lucalpg.phonemod.client;

import dev.lucalpg.phonemod.PhoneMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class PhoneModClient implements ClientModInitializer {
    private static KeyBinding openPhoneKey;
    private static boolean phoneOpen;
    private static float animation;
    private static boolean wasMouseDown;

    @Override
    public void onInitializeClient() {
        PhoneTimeSettings.load();
        PhoneMessagesScreen.registerNetworking();
        openPhoneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.phonemod.open_phone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_P,
                KeyBinding.Category.create(Identifier.of("phonemod", "phonecontrols"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openPhoneKey.wasPressed()) {
                phoneOpen = !phoneOpen;
                PhoneHudRenderer.setSettingsOpen(false);
            }
            float target = phoneOpen ? 1.0F : 0.0F;
            animation += (target - animation) * 0.15F;
            if (Math.abs(target - animation) < 0.001F) animation = target;
            handleMouseClick(client);
            PhoneSpeakingTracker.tick();
            PhoneCalls.tick();
        });
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                if (animation > 0.001F) PhoneHudRenderer.render(drawContext, client, animation);
                else PhoneNotifications.renderBanner(drawContext, client);
                PhoneCalls.render(drawContext, client);
            }
        });
        PhoneMod.LOGGER.info("PhoneMod client controls registered.");
    }

    private static void handleMouseClick(MinecraftClient client) {
        if (client.getWindow() == null) return;
        long handle = client.getWindow().getHandle();
        boolean down = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (down && !wasMouseDown) {
            double scaleX = (double) client.getWindow().getScaledWidth() / client.getWindow().getWidth();
            double scaleY = (double) client.getWindow().getScaledHeight() / client.getWindow().getHeight();
            int x = (int) (client.mouse.getX() * scaleX);
            int y = (int) (client.mouse.getY() * scaleY);
            PhoneCalls.handleClick(x, y, client.getWindow().getScaledWidth());
            if (phoneOpen) PhoneHudRenderer.handleClick(x, y, client.getWindow().getScaledWidth(),
                    client.getWindow().getScaledHeight());
        }
        wasMouseDown = down;
    }

    public static boolean isPhoneOpen() { return phoneOpen; }
    public static float getAnimationProgress() { return animation; }
}
