package dev.lucalpg.phonemod.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.lucalpg.phonemod.PhoneMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class PhoneModClient implements ClientModInitializer {
    private static KeyBinding openPhoneKey;
    private static boolean phoneOpen;
    private static float animation;

    @Override
    public void onInitializeClient() {
        openPhoneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.phonemod.open_phone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_P,
                "key.category.phonemod.phonecontrols"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openPhoneKey.wasPressed()) phoneOpen = !phoneOpen;
            float target = phoneOpen ? 1.0F : 0.0F;
            animation += (target - animation) * 0.15F;
            if (Math.abs(target - animation) < 0.001F) animation = target;
            PhoneSpeakingTracker.tick();
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("phone")
                .then(literal("timezone")
                    .then(argument("zone", StringArgumentType.word()).executes(context -> {
                        String zone = StringArgumentType.getString(context, "zone");
                        boolean valid = PhoneTimeSettings.setZone(zone);
                        context.getSource().sendFeedback(Text.literal(valid
                                ? "Phone time zone set to " + PhoneTimeSettings.getZoneId()
                                : "Unknown time zone. Try Europe/Berlin, America/Toronto or America/New_York."));
                        return valid ? 1 : 0;
                    })))
                .then(literal("timeformat")
                    .then(argument("format", StringArgumentType.word()).executes(context -> {
                        String format = StringArgumentType.getString(context, "format");
                        if (!format.equalsIgnoreCase("12h") && !format.equalsIgnoreCase("24h")) {
                            context.getSource().sendFeedback(Text.literal("Use 12h or 24h."));
                            return 0;
                        }
                        PhoneTimeSettings.set24Hour(format.equalsIgnoreCase("24h"));
                        context.getSource().sendFeedback(Text.literal("Phone time format set to " + format.toUpperCase()));
                        return 1;
                    }))));
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && animation > 0.001F) {
                PhoneHudRenderer.render(drawContext, client, animation);
            }
        });
        PhoneMod.LOGGER.info("PhoneMod client controls registered.");
    }

    public static boolean isPhoneOpen() { return phoneOpen; }
    public static float getAnimationProgress() { return animation; }
}
