package dev.lucalpg.phonemod.client;

import dev.lucalpg.phonemod.PhoneMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class PhoneModClient implements ClientModInitializer {
    private static KeyBinding openPhoneKey;
    private static boolean phoneOpen;
    private static float animation;

    @Override
    public void onInitializeClient() {
        openPhoneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.phonemod.open_phone",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                "key.category.phonemod.phonecontrols"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openPhoneKey.wasPressed()) {
                phoneOpen = !phoneOpen;
            }

            float target = phoneOpen ? 1.0F : 0.0F;
            animation += (target - animation) * 0.15F;
            if (Math.abs(target - animation) < 0.001F) {
                animation = target;
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || animation <= 0.001F) {
                return;
            }
            PhoneHudRenderer.render(drawContext, client, animation);
        });

        PhoneMod.LOGGER.info("PhoneMod client controls registered.");
    }

    public static boolean isPhoneOpen() {
        return phoneOpen;
    }

    public static float getAnimationProgress() {
        return animation;
    }
}
