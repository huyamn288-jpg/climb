package com.example;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExampleMod implements ModInitializer {
	public static final String MOD_ID = "climb-gloves";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	// Climbing gloves: put them in the offhand slot
	public static final ResourceKey<Item> GLOVES_KEY =
			ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "climbing_gloves"));

	public static final Item CLIMBING_GLOVES = Registry.register(
			BuiltInRegistries.ITEM,
			GLOVES_KEY,
			new Item(new Item.Properties().setId(GLOVES_KEY).stacksTo(1))
	);

	private static final double CLIMB_SPEED = 0.2;   // blocks per tick going up
	private static final double SLIDE_SPEED = -0.06; // slow fall while touching a wall

	@Override
	public void onInitialize() {
		ServerTickEvents.END_SERVER_TICK.register(this::tick);
		LOGGER.info("Climb Gloves loaded!");
	}

	private void tick(MinecraftServer server) {
		long t = server.getTickCount();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.getOffhandItem().is(CLIMBING_GLOVES)) continue;
			if (!player.horizontalCollision) continue; // only when pressing against a wall
			if (player.isSpectator() || player.getAbilities().flying) continue;
			if (!(player.level() instanceof ServerLevel level)) continue;

			Vec3 move = player.getDeltaMovement();

			if (player.isShiftKeyDown()) {
				// Holding shift: stick to the wall without moving
				player.setDeltaMovement(0.0, 0.0, 0.0);
			} else if (move.y <= 0.0 && player.zza > 0) {
				// Pressing forward into the wall: climb up
				player.setDeltaMovement(move.x * 0.3, CLIMB_SPEED, move.z * 0.3);
			} else {
				// Touching the wall without climbing: slide down slowly
				player.setDeltaMovement(move.x * 0.3, Math.max(move.y, SLIDE_SPEED), move.z * 0.3);
			}
			player.resetFallDistance();

			// Hand animation: grip particles alternate between left and right hand
			if (t % 3 == 0) {
				Vec3 look = player.getLookAngle();
				Vec3 right = new Vec3(-look.z, 0.0, look.x).normalize();
				double side = ((t / 6) % 2 == 0) ? 0.3 : -0.3;
				double handY = player.getY() + 1.1 + ((t % 12) / 12.0) * 0.5;
				double hx = player.getX() + right.x * side + look.x * 0.35;
				double hz = player.getZ() + right.z * side + look.z * 0.35;

				DustParticleOptions grip = new DustParticleOptions(0xCCCCCC, 0.8f);
				level.sendParticles(grip, hx, handY, hz, 2, 0.05, 0.05, 0.05, 0.0);
				level.sendParticles(ParticleTypes.CRIT, hx, handY, hz, 1, 0.0, 0.0, 0.0, 0.0);
			}

			// Soft step sound every 10 ticks while climbing
			if (t % 10 == 0 && move.y > 0.0) {
				level.playSound(null, player.blockPosition(), SoundEvents.STONE_STEP, SoundSource.PLAYERS, 0.4f, 1.3f);
			}
		}
	}
}
