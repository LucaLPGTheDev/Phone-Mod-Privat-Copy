package dev.lucalpg.phonemod;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PhoneMod implements ModInitializer {
    public static final String MOD_ID = "phonemod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PhoneMessagesService.initialize();
        LOGGER.info("PhoneMod initialized.");
    }
}
