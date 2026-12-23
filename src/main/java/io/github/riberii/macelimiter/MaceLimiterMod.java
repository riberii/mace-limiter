package io.github.riberii.macelimiter;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MaceLimiterMod implements ModInitializer {
	public static final String MOD_ID = "mace-limiter";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Mace Limiter initialized.");
	}
}
