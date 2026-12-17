package com.ugar.entity;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Аниме-девочка, прислужница Диева. Пять видов, у каждой своя способность:
 * 0 Сакура  — целительница: лечит Диева и ослабляет игрока;
 * 1 Юки     — «ледяное дыхание»: замедляет и вяжет руки холодом;
 * 2 Асука   — «огненный нрав»: поджигает игрока;
 * 3 Куроми  — «теневой шаг»: телепортируется за спину и наносит иссушающий удар;
 * 4 Мирай   — «проклятие»: слепота, тошнота, слабость.
 * Исчезают через две минуты.
 */
public class AnimeGirlEntity extends Monster {
	public static final String[] NAMES = {"Сакура", "Юки", "Асука", "Куроми", "Мирай"};
	private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(AnimeGirlEntity.class, EntityDataSerializers.INT);

	private int abilityCooldown = 50;

	public AnimeGirlEntity(EntityType<? extends AnimeGirlEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createGirlAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 34.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.38)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.35, true));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(VARIANT, 0);
	}

	public int getVariant() {
		return this.entityData.get(VARIANT);
	}

	public void setVariant(int variant) {
		int v = Mth.clamp(variant, 0, NAMES.length - 1);
		this.entityData.set(VARIANT, v);
		this.setCustomName(Component.literal(NAMES[v]));
		this.setCustomNameVisible(true);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.tickCount > 2400) {
			this.discard();
			return;
		}
		ServerPlayer focus = Combat.nearestPlayer(level, this, 40.0);
		if (focus == null) {
			return;
		}
		if (this.getTarget() == null && !focus.isCreative()) {
			this.setTarget(focus);
		}
		if (--this.abilityCooldown > 0) {
			return;
		}
		double dist = this.distanceToSqr(focus);
		switch (this.getVariant()) {
			case 0 -> sakura(level, focus, dist);
			case 1 -> yuki(level, focus, dist);
			case 2 -> asuka(level, focus, dist);
			case 3 -> kuromi(level, focus, dist);
			default -> mirai(level, focus, dist);
		}
	}

	private Vec3 chest() {
		return new Vec3(this.getX(), this.getY() + 1.2, this.getZ());
	}

	private static Vec3 chest(LivingEntity e) {
		return new Vec3(e.getX(), e.getY() + 1.0, e.getZ());
	}

	/** Сакура: лечит Диева и ослабляет игрока. */
	private void sakura(ServerLevel level, ServerPlayer focus, double dist) {
		List<DievEntity> bosses = level.getEntitiesOfClass(DievEntity.class, this.getBoundingBox().inflate(30.0));
		if (!bosses.isEmpty()) {
			DievEntity boss = bosses.get(0);
			if (boss.getHealth() < boss.getMaxHealth()) {
				boss.heal(12.0F);
				boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0));
				Combat.beam(level, ParticleTypes.HEART, this.chest(), chest(boss), 8);
			}
		}
		if (dist < 196.0) {
			focus.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, focus.getX(), focus.getY() + 1.0, focus.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
		}
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 1.6F);
		this.abilityCooldown = 90;
	}

	/** Юки: ледяное дыхание. */
	private void yuki(ServerLevel level, ServerPlayer focus, double dist) {
		if (dist < 144.0) {
			focus.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
			focus.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 100, 1));
			Combat.beam(level, ParticleTypes.SNOWFLAKE, this.chest(), chest(focus), 14);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 1.2F, 1.0F);
		}
		this.abilityCooldown = 80;
	}

	/** Асука: огненный нрав. */
	private void asuka(ServerLevel level, ServerPlayer focus, double dist) {
		if (dist < 100.0) {
			focus.setRemainingFireTicks(120);
			this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 80, 1));
			Combat.beam(level, ParticleTypes.FLAME, this.chest(), chest(focus), 14);
			level.sendParticles(ParticleTypes.FLAME, focus.getX(), focus.getY() + 1.0, focus.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2F, 1.2F);
		}
		this.abilityCooldown = 90;
	}

	/** Куроми: прыгает за спину игрока и бьёт иссушающим ударом. */
	private void kuromi(ServerLevel level, ServerPlayer focus, double dist) {
		if (dist < 12.0) {
			focus.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
			level.sendParticles(ParticleTypes.SMOKE, focus.getX(), focus.getY() + 1.0, focus.getZ(), 14, 0.3, 0.5, 0.3, 0.03);
			this.abilityCooldown = 50;
			return;
		}
		if (dist > 25.0 && dist < 400.0) {
			Vec3 look = focus.getLookAngle();
			double nx = focus.getX() - look.x * 1.6;
			double nz = focus.getZ() - look.z * 1.6;
			double ny = focus.getY();
			AABB box = this.getBoundingBox().move(nx - this.getX(), ny - this.getY(), nz - this.getZ());
			if (level.noCollision(this, box)) {
				level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.4, 0.8, 0.4, 0.4);
				this.setPos(nx, ny, nz);
				level.sendParticles(ParticleTypes.PORTAL, nx, ny + 1.0, nz, 30, 0.4, 0.8, 0.4, 0.4);
				level.playSound(null, nx, ny, nz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.2F, 1.0F);
			}
		}
		this.abilityCooldown = 50;
	}

	/** Мирай: проклятие. */
	private void mirai(ServerLevel level, ServerPlayer focus, double dist) {
		if (dist < 256.0) {
			focus.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
			focus.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
			focus.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
			Combat.beam(level, ParticleTypes.WITCH, this.chest(), chest(focus), 16);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.2F, 0.7F);
		}
		this.abilityCooldown = 110;
	}
}
