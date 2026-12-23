package io.github.riberii.macelimiter;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MaceLimiterMod implements ModInitializer {
	public static final String MOD_ID = "mace-limiter";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Lazy chunk-load sanitization (runs once per chunk load; zero per-tick world scanning).
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
				// Never force ungenerated loot tables to unpack on chunk load.
				if (blockEntity instanceof RandomizableContainer randomizable && randomizable.getLootTable() != null) {
					continue;
				}
				if (blockEntity instanceof Container container) {
					MaceSanitizer.sanitizeContainer(container);
				}
			}
		});

		// Lazy entity-load sanitization for dropped items, item frames, living entities,
		// armor stands, mannequins, chest minecarts/boats, llamas, etc.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Player player) {
				MaceSanitizer.sanitizePlayer(player);
			} else {
				if (entity instanceof ItemEntity itemEntity) {
					MaceSanitizer.sanitizeStack(itemEntity.getItem());
				} else if (entity instanceof ItemFrame itemFrame) {
					MaceSanitizer.sanitizeStack(itemFrame.getItem());
				}
				if (entity instanceof LivingEntity livingEntity) {
					MaceSanitizer.sanitizeEntityEquipment(livingEntity);
				}
				if (entity instanceof Container container) {
					if (entity instanceof RandomizableContainer randomizable && randomizable.getLootTable() != null) {
						return;
					}
					MaceSanitizer.sanitizeContainer(container);
				}
			}
		});

		LOGGER.info("Mace Limiter initialized.");
	}
}
