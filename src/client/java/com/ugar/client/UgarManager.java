package com.ugar;

import com.ugar.entity.DievEntity;
import com.ugar.entity.ModEntityTypes;
import com.ugar.network.UgarSyncPayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Вся логика шкалы «Угар» (на стороне сервера).
 *
 * - каждая бутылка Муската добавляет 20 Угара; шкала медленно падает;
 * - с 20+ начинает «плыть» экран (тошнота волнами), с 50+ — замедление;
 * - при 100 (пять бутылок) начинается ТРИП (~75 секунд): тошнота, темнота, слепота,
 *   шатание (на клиенте), рвота жёлто-зелёной жижей с кусочками мяса, ложные звуки;
 * - после трипа через ~7 секунд приходит босс Диев.
 */
public final class UgarManager {
	public static final float MAX = 100.0F;
	public static final int TRIP_LENGTH = UgarConstants.TRIP_LENGTH;
	private static final float DECAY_PER_TICK = 0.011F;   // бутылка выветривается ~90 секунд
	private static final int DIEV_DELAY = 140;            // 7 секунд после трипа

	private static final BlockState[] SLURRY = {
			blockState("yellow_concrete_powder"),
			blockState("lime_concrete_powder"),
			Blocks.SLIME_BLOCK.defaultBlockState(),
			blockState("yellow_concrete_powder"),
	};
	private static final BlockState[] MEAT = {
			Blocks.NETHER_WART_BLOCK.defaultBlockState(),
			blockState("red_terracotta"),
	};

	/** Получить состояние блока по его стандартному ID Minecraft. */
	private static BlockState blockState(String path) {
		return BuiltInRegistries.BLOCK
				.getValue(ResourceLocation.withDefaultNamespace(path))
				.defaultBlockState();
	}
	private static final Map<UUID, PlayerState> STATES = new HashMap<>();

	private static final class PlayerState {
		float level;
		int tripAge = -1;
		int dievCountdown = -1;
		int syncTimer;
		boolean wasActive;
	}

	private UgarManager() {
	}

	/** Добавить Угар игроку (вызывается при выпивании). */
	public static void addUgar(ServerPlayer player, float amount) {
		PlayerState s = STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState());
		if (s.tripAge >= 0) {
			return; // уже в трипе
		}
		s.level = Math.min(MAX, s.level + amount);
		if (s.level >= MAX) {
			startTrip(player, s);
		}
		sync(player, s);
	}

	public static void tick(MinecraftServer server) {
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		Set<UUID> online = new HashSet<>();
		for (ServerPlayer p : players) {
			online.add(p.getUUID());
		}
		STATES.keySet().removeIf(id -> !online.contains(id));

		for (ServerPlayer p : players) {
			PlayerState s = STATES.get(p.getUUID());
			if (s == null) {
				continue;
			}
			if (!p.isAlive()) {
				ServerPlayNetworking.send(p, new UgarSyncPayload(0.0F, -1, TRIP_LENGTH));
				STATES.remove(p.getUUID());
				continue;
			}
			if (!(p.level() instanceof ServerLevel level)) {
				continue;
			}
			tickPlayer(p, level, s);
		}
	}

	private static void tickPlayer(ServerPlayer p, ServerLevel level, PlayerState s) {
		if (s.tripAge >= 0) {
			tickTrip(p, level, s);
		} else if (s.level > 0.0F) {
			s.level = Math.max(0.0F, s.level - DECAY_PER_TICK);
			tickDrunk(p, level, s);
		}

		if (s.dievCountdown > 0) {
			s.dievCountdown--;
			if (s.dievCountdown == 0) {
				spawnDiev(p, level);
				s.dievCountdown = -1;
			}
		}

		boolean active = s.level > 0.0F || s.tripAge >= 0;
		if (active != s.wasActive) {
			s.wasActive = active;
			s.syncTimer = 0;
			sync(p, s);
		} else if (active && ++s.syncTimer >= 4) {
			s.syncTimer = 0;
			sync(p, s);
		}
	}

	// ------------------------------------------------------------------ лёгкое опьянение

	private static void tickDrunk(ServerPlayer p, ServerLevel level, PlayerState s) {
		if (s.level < 20.0F) {
			return;
		}
		int t = p.tickCount;
		RandomSource r = p.getRandom();
		if (t % 20 == 0) {
			// «волны»: чем выше Угар, тем дольше из каждых 10 секунд мир плывёт
			int phase = (t / 20) % 10;
			if (phase < (int) (s.level / 10.0F)) {
				p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 70, 0, false, false, false));
			}
			if (s.level >= 50.0F) {
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, s.level >= 80.0F ? 1 : 0, false, false, false));
				p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 50, 0, false, false, false));
			}
		}
		if (s.level >= 35.0F && r.nextInt(600) == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.9F, 0.9F + r.nextFloat() * 0.3F);
		}
	}

	// ------------------------------------------------------------------ ТРИП

	private static void startTrip(ServerPlayer p, PlayerState s) {
		s.tripAge = 0;
		s.level = MAX;
		p.sendSystemMessage(Component.literal("Угар накрыл тебя с головой...").withStyle(ChatFormatting.YELLOW));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 0.7F);
	}

	private static void tickTrip(ServerPlayer p, ServerLevel level, PlayerState s) {
		int age = s.tripAge;
		RandomSource r = p.getRandom();

		if (age % 20 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 40, 1, false, false, false));
		}
		// «провал»: глаза закрываются сами
		for (int start : UgarConstants.MICROSLEEPS) {
			if (age == start) {
				p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, UgarConstants.MICROSLEEP_LENGTH, 0, false, false, false));
			}
		}
		for (int start : UgarConstants.VOMIT_STARTS) {
			int rel = age - start;
			if (rel >= 0 && rel < UgarConstants.VOMIT_LENGTH) {
				vomit(p, level, rel);
			}
		}
		// пульс в ушах и икота
		if (age % 70 == 35) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.7F, 0.9F);
		}
		if (r.nextInt(160) == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.9F, 0.8F + r.nextFloat() * 0.3F);
		}

		s.tripAge++;
		if (s.tripAge >= TRIP_LENGTH) {
			endTrip(p, s);
		}
	}

	private static void endTrip(ServerPlayer p, PlayerState s) {
		s.tripAge = -1;
		s.level = 0.0F;
		p.removeEffect(MobEffects.NAUSEA);
		p.sendSystemMessage(Component.literal("Отпустило... Но по твоим следам уже идёт Диев.").withStyle(ChatFormatting.GRAY));
		s.dievCountdown = DIEV_DELAY;
	}

	/** Рвота: игрок наклоняется, жёлто-зелёная жижа и кусочки мяса летят вперёд-вниз. */
	private static void vomit(ServerPlayer p, ServerLevel level, int rel) {
		RandomSource r = p.getRandom();
		if (rel == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 1, false, false, false));
			p.causeFoodExhaustion(3.0F);
		}
		if (rel % 5 == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.5F + r.nextFloat() * 0.3F);
		}
		// Направление: куда смотрит игрок по горизонтали, но наклон 50° вниз (клиент наклоняет камеру так же)
		double yaw = Math.toRadians(p.getYRot());
		double pitch = Math.toRadians(50.0);
		Vec3 dir = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
		Vec3 mouth = p.getEyePosition().add(dir.scale(0.3)).add(0.0, -0.1, 0.0);
		for (int i = 0; i < 8; i++) {
			BlockState st = r.nextInt(6) == 0 ? MEAT[r.nextInt(MEAT.length)] : SLURRY[r.nextInt(SLURRY.length)];
			double speed = 0.22 + r.nextDouble() * 0.25;
			double vx = dir.x + (r.nextDouble() - 0.5) * 0.4;
			double vy = dir.y + (r.nextDouble() - 0.5) * 0.3;
			double vz = dir.z + (r.nextDouble() - 0.5) * 0.4;
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), mouth.x, mouth.y, mouth.z, 0, vx, vy, vz, speed);
		}
	}

	// ------------------------------------------------------------------ Диев

	private static void spawnDiev(ServerPlayer p, ServerLevel level) {
		if (!level.getEntitiesOfClass(DievEntity.class, p.getBoundingBox().inflate(128.0)).isEmpty()) {
			return; // один Диев на район — достаточно
		}
		double ang = p.getRandom().nextDouble() * Math.PI * 2.0;
		int dx = (int) (Math.cos(ang) * 14.0);
		int dz = (int) (Math.sin(ang) * 14.0);
		BlockPos spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition().offset(dx, 0, dz));
		if (Math.abs(spot.getY() - p.blockPosition().getY()) > 10) {
			spot = p.blockPosition().offset(dx / 3, 0, dz / 3); // пещера/потолок — ставим ближе
		}
		DievEntity diev = new DievEntity(ModEntityTypes.DIEV, level);
		diev.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		diev.setPersistenceRequired();
		diev.setTarget(p);
		level.addFreshEntity(diev);

		level.playSound(null, spot.getX(), spot.getY(), spot.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3.0F, 0.8F);
		p.sendSystemMessage(Component.literal("Диев пришёл за тобой!").withStyle(ChatFormatting.DARK_RED));
	}

	private static void sync(ServerPlayer p, PlayerState s) {
		ServerPlayNetworking.send(p, new UgarSyncPayload(s.level, s.tripAge, TRIP_LENGTH));
	}
}
