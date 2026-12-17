package com.ugar.entity;

import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Страшный летающий дракон, пять видов:
 * 0 Огненный — поджигает; 1 Ледяной — замораживает; 2 Дракон Бездны — слепит и тошнит;
 * 3 Иссушающий — вешает Иссушение; 4 Ядовитый — яд и голод.
 * Дышит на игрока каждые 2 секунды и кусается. Исчезает через две минуты.
 */
public class DragonEntity extends Monster {
	public static final String[] NAMES = {"Огненный дракон", "Ледяной дракон", "Дракон Бездны", "Иссушающий дракон", "Ядовитый дракон"};
	private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);

	public DragonEntity(EntityType<? extends DragonEntity> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 20, true);
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createDragonAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 70.0)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FLYING_SPEED, 0.8)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.ARMOR, 4.0);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new FlyingPathNavigation(this, level);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.3, true));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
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
		if (this.tickCount % 40 == 0 && this.distanceToSqr(focus) < 196.0) {
			breathe(level, focus);
		}
	}

	private void breathe(ServerLevel level, ServerPlayer focus) {
		Vec3 from = new Vec3(this.getX(), this.getEyeY(), this.getZ());
		Vec3 dir = new Vec3(focus.getX() - from.x, focus.getY() + 1.0 - from.y, focus.getZ() - from.z).normalize();
		int variant = this.getVariant();
		ParticleOptions particle = switch (variant) {
			case 0 -> ParticleTypes.FLAME;
			case 1 -> ParticleTypes.SNOWFLAKE;
			case 2 -> ParticleTypes.PORTAL;
			case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
			default -> ParticleTypes.COMPOSTER;
		};
		for (int i = 0; i < 20; i++) {
			double speed = 0.5 + this.random.nextDouble() * 0.6;
			level.sendParticles(particle,
					from.x + dir.x, from.y + dir.y, from.z + dir.z, 0,
					dir.x + (this.random.nextDouble() - 0.5) * 0.3,
					dir.y + (this.random.nextDouble() - 0.5) * 0.3,
					dir.z + (this.random.nextDouble() - 0.5) * 0.3,
					speed);
		}
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5F, 1.4F);

		if (this.distanceToSqr(focus) < 144.0) {
			switch (variant) {
				case 0 -> focus.setRemainingFireTicks(140);
				case 1 -> {
					focus.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 140, 2));
					focus.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 140, 1));
				}
				case 2 -> {
					focus.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
					focus.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
					focus.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0));
				}
				case 3 -> focus.addEffect(new MobEffectInstance(MobEffects.WITHER, 140, 2));
				default -> {
					focus.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 2));
					focus.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1));
				}
			}
		}
	}
}
