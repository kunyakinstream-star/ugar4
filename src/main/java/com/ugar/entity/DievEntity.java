package com.ugar.entity;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Диев — злой моб-человек с ножом и «розочкой».
 *
 * Очень агрессивный: бросается на игрока (рывки, прыжки), на КАЖДОМ взмахе вешает
 * негативный эффект, не теряет цель даже за стеной. Во время боя постоянно призывает
 * аниме-девочек (5 видов, у каждой своя способность) и драконов (5 видов).
 * На 75% / 50% / 25% здоровья — «большой призыв» и оглушающий рёв.
 * Из него выпадает бутылка водки.
 */
public class DievEntity extends Monster {
	private static final float[] BIG_SUMMON_AT = {0.75F, 0.50F, 0.25F};

	private final ServerBossEvent bossEvent = new ServerBossEvent(
			UUID.randomUUID(),
			Component.translatable("entity.ugar.diev"),
			BossEvent.BossBarColor.RED,
			BossEvent.BossBarOverlay.NOTCHED_10
	);
	private int summonCooldown = 50;
	private int chargeCooldown = 80;
	private int effectIndex;
	private int bigSummons;
	private boolean enraged;

	public DievEntity(EntityType<? extends DievEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createDievAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 400.0)
				.add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.ARMOR, 8.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5, true));
		this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.45F));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossEvent.removePlayer(player);
	}

	// ------------------------------------------------------------------ мозги боя

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));

		// Цель не теряем: если её нет — берём ближайшего игрока (даже за стеной).
		LivingEntity focus = this.getTarget();
		if (focus == null || !focus.isAlive()) {
			ServerPlayer near = Combat.nearestPlayer(level, this, 64.0);
			focus = near;
			if (near != null && !near.isCreative()) {
				this.setTarget(near);
			}
		}
		if (focus == null) {
			return;
		}

		if (!this.enraged && this.getHealth() < this.getMaxHealth() * 0.5F) {
			this.enraged = true;
			AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.setBaseValue(0.40);
			}
			say(level, "Диев в ярости!", ChatFormatting.DARK_RED);
		}

		// «Большой призыв» на 75% / 50% / 25%
		while (this.bigSummons < BIG_SUMMON_AT.length && this.getHealth() < this.getMaxHealth() * BIG_SUMMON_AT[this.bigSummons]) {
			this.bigSummons++;
			bigSummon(level, focus);
		}

		// Рывок к игроку
		if (--this.chargeCooldown <= 0) {
			double d = this.distanceToSqr(focus);
			if (d > 64.0 && d < 4096.0) {
				this.addEffect(new MobEffectInstance(MobEffects.SPEED, 50, 2));
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5F, 1.1F);
			}
			this.chargeCooldown = 90 + this.random.nextInt(50);
		}

		// Обычный призыв
		if (--this.summonCooldown <= 0) {
			castSummon(level, focus);
			this.summonCooldown = (this.enraged ? 90 : 130) + this.random.nextInt(50);
		}
	}

	/** Каждый взмах ножа/розочки накладывает негативный эффект, иногда запускает призыв. */
	@Override
	public void swing(InteractionHand hand) {
		super.swing(hand);
		if (this.level() instanceof ServerLevel level) {
			ServerPlayer near = Combat.nearestPlayer(level, this, 6.0);
			LivingEntity target = this.getTarget() != null ? this.getTarget() : near;
			if (target != null && this.distanceToSqr(target) < 22.0) {
				afflict(level, target);
				if (this.random.nextInt(4) == 0) {
					this.summonCooldown = Math.min(this.summonCooldown, 4); // призыв прямо посреди атаки
				}
			}
		}
	}

	private void afflict(ServerLevel level, LivingEntity target) {
		MobEffectInstance effect = switch (this.effectIndex++ % 8) {
			case 0 -> new MobEffectInstance(MobEffects.POISON, 120, 1);
			case 1 -> new MobEffectInstance(MobEffects.WEAKNESS, 200, 1);
			case 2 -> new MobEffectInstance(MobEffects.SLOWNESS, 120, 1);
			case 3 -> new MobEffectInstance(MobEffects.WITHER, 100, 1);
			case 4 -> new MobEffectInstance(MobEffects.NAUSEA, 160, 0);
			case 5 -> new MobEffectInstance(MobEffects.BLINDNESS, 70, 0);
			case 6 -> new MobEffectInstance(MobEffects.HUNGER, 240, 2);
			default -> new MobEffectInstance(MobEffects.MINING_FATIGUE, 240, 1);
		};
		target.addEffect(effect);
		level.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
	}

	// ------------------------------------------------------------------ призыв

	private void castSummon(ServerLevel level, LivingEntity focus) {
		if (countMinions(level) >= 10) {
			return;
		}
		if (this.random.nextInt(5) < 3) {
			int count = this.enraged ? 3 : 2;
			say(level, "Диев: «Девочки, ко мне!»", ChatFormatting.LIGHT_PURPLE);
			int start = this.random.nextInt(AnimeGirlEntity.NAMES.length);
			for (int i = 0; i < count; i++) {
				spawnGirl(level, focus, (start + i) % AnimeGirlEntity.NAMES.length);
			}
		} else {
			say(level, "Диев призывает дракона!", ChatFormatting.GOLD);
			spawnDragon(level, focus, this.random.nextInt(DragonEntity.NAMES.length));
		}
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2.0F, 0.9F);
		level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.6, 1.0, 0.6, 0.15);
	}

	private void bigSummon(ServerLevel level, LivingEntity focus) {
		say(level, "Диев издаёт чудовищный рёв и зовёт всех!", ChatFormatting.DARK_RED);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3.0F, 0.7F);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 1.0, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < 625.0) {
				p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0));
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
			}
		}
		for (int i = 0; i < 3; i++) {
			spawnGirl(level, focus, this.random.nextInt(AnimeGirlEntity.NAMES.length));
		}
		spawnDragon(level, focus, this.random.nextInt(DragonEntity.NAMES.length));
		spawnDragon(level, focus, this.random.nextInt(DragonEntity.NAMES.length));
	}

	private int countMinions(ServerLevel level) {
		List<Mob> minions = level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(48.0),
				m -> m instanceof AnimeGirlEntity || m instanceof DragonEntity);
		return minions.size();
	}

	private void spawnGirl(ServerLevel level, LivingEntity focus, int variant) {
		AnimeGirlEntity girl = new AnimeGirlEntity(ModEntityTypes.ANIME_GIRL, level);
		double ang = this.random.nextDouble() * Math.PI * 2.0;
		double r = 2.5 + this.random.nextDouble() * 2.0;
		girl.setPos(this.getX() + Math.cos(ang) * r, this.getY(), this.getZ() + Math.sin(ang) * r);
		girl.setVariant(variant);
		if (focus instanceof ServerPlayer sp && !sp.isCreative()) {
			girl.setTarget(sp);
		}
		level.addFreshEntity(girl);
		level.sendParticles(ParticleTypes.HEART, girl.getX(), girl.getY() + 1.8, girl.getZ(), 6, 0.4, 0.4, 0.4, 0.02);
	}

	private void spawnDragon(ServerLevel level, LivingEntity focus, int variant) {
		DragonEntity dragon = new DragonEntity(ModEntityTypes.DRAGON, level);
		double ang = this.random.nextDouble() * Math.PI * 2.0;
		dragon.setPos(this.getX() + Math.cos(ang) * 3.0, this.getY() + 3.5, this.getZ() + Math.sin(ang) * 3.0);
		dragon.setVariant(variant);
		if (focus instanceof ServerPlayer sp && !sp.isCreative()) {
			dragon.setTarget(sp);
		}
		level.addFreshEntity(dragon);
		level.sendParticles(ParticleTypes.PORTAL, dragon.getX(), dragon.getY() + 0.7, dragon.getZ(), 40, 0.8, 0.8, 0.8, 0.5);
		level.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0F, 1.2F);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel serverLevel) {
			for (Mob m : serverLevel.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(64.0),
					mob -> mob instanceof AnimeGirlEntity || mob instanceof DragonEntity)) {
				serverLevel.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
				m.discard();
			}
			say(serverLevel, "Диев повержен!", ChatFormatting.GREEN);
		}
	}

	private void say(ServerLevel level, String text, ChatFormatting color) {
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(this) < 4096.0) {
				p.sendSystemMessage(Component.literal(text).withStyle(color));
			}
		}
	}
}
