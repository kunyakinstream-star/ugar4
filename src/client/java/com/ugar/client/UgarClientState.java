package com.ugar.client;

import com.ugar.UgarConstants;
import com.ugar.UgarMod;
import com.ugar.network.UgarSyncPayload;
import java.nio.file.Files;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Клиентская часть опьянения: качание камеры, шатание, «скольжение» по инерции, спотыкания,
 * наклон головы при рвоте, веки и включение шейдера следов.
 * Никаких мигающих цветов — только то, что бывает у пьяного человека.
 */
public final class UgarClientState {
	public static float level;
	public static int tripAge = -1;
	public static int tripLength = UgarConstants.TRIP_LENGTH;
	public static float displayLevel;
	/** Насколько опущены веки (0..0.5 высоты экрана с каждой стороны). */
	public static float eyelid;

	private static final Random RNG = new Random();
	private static final Identifier FX_LIGHT = UgarMod.id("drunk_light");
	private static final Identifier FX_HEAVY = UgarMod.id("drunk_heavy");
	/** Если игра вылетает при опьянении — создай файл config/ugar-no-trails.txt, и шейдер следов отключится. */
	private static final boolean NO_TRAILS = Files.exists(FabricLoader.getInstance().getConfigDir().resolve("ugar-no-trails.txt"));

	private static Identifier activeFx;
	private static int age;
	private static int blink;
	private static int stumble;
	private static int stumbleDir = 1;
	private static double lastVx;
	private static double lastVz;

	private UgarClientState() {
	}

	public static void apply(UgarSyncPayload payload) {
		level = payload.level();
		tripAge = payload.tripAge();
		tripLength = payload.tripLength();
	}

	public static boolean tripping() {
		return tripAge >= 0;
	}

	/** 0..1 — степень опьянения. */
	public static float intensity() {
		if (tripping()) {
			float t = tripAge / (float) Math.max(1, tripLength);
			float rise = Mth.clamp(tripAge / 160.0F, 0.0F, 1.0F);
			float fall = Mth.clamp((1.0F - t) / 0.08F, 0.0F, 1.0F);
			return Math.max(0.6F, rise * fall);
		}
		return Mth.clamp((level - 15.0F) / 85.0F, 0.0F, 1.0F) * 0.75F;
	}

	private static void setFx(Identifier id) {
		if (id == null) {
			PostFx.clear();
		} else {
			PostFx.set(id);
		}
		activeFx = id;
	}

	private static void updateFx(boolean trip) {
		Identifier want = null;
		if (!NO_TRAILS) {
			if (trip || level >= 70.0F) {
				want = FX_HEAVY;
			} else if (level >= 35.0F) {
				want = FX_LIGHT;
			}
		}
		if (want != activeFx) {
			setFx(want);
		}
	}

	public static void tick(Minecraft client) {
		LocalPlayer p = client.player;
		if (p == null) {
			// вышли из мира — сбрасываем всё, чтобы ничего не «залипало»
			level = 0.0F;
			tripAge = -1;
			displayLevel = 0.0F;
			eyelid = 0.0F;
			lastVx = 0.0;
			lastVz = 0.0;
			if (activeFx != null) {
				setFx(null);
			}
			return;
		}
		if (client.isPaused()) {
			return;
		}
		age++;
		boolean trip = tripping();
		updateFx(trip);

		float k = intensity();
		boolean vomiting = trip && UgarConstants.isVomiting(tripAge);
		boolean asleep = trip && UgarConstants.isMicrosleep(tripAge);

		// --- веки: тяжелеют, моргают чаще, в «провале» закрываются совсем
		float lidTarget = (trip || level >= 15.0F) ? 0.03F + 0.10F * k : 0.0F;
		if (k > 0.2F && RNG.nextInt(trip ? 90 : 220) == 0) {
			blink = 9;
		}
		if (blink > 0) {
			blink--;
			lidTarget = 0.5F;
		}
		if (vomiting) {
			lidTarget = 0.32F;
		}
		if (asleep) {
			lidTarget = 0.5F;
		}
		eyelid += (lidTarget - eyelid) * 0.35F;

		if (!trip && level < 15.0F) {
			lastVx = 0.0;
			lastVz = 0.0;
			return;
		}

		float t = age;
		float tripBoost = trip ? 1.0F : 0.0F;

		// --- камера «плывёт»: медленный дрейф влево-вправо и вверх-вниз
		float yawSway = (float) (Math.cos(t * 0.031) * 0.45 + Math.cos(t * 0.0137 + 1.3) * 0.4);
		float pitchSway = (float) (Math.sin(t * 0.023) * 0.12);
		p.setYRot(p.getYRot() + yawSway * k * (1.0F + tripBoost));
		float pitch = p.getXRot() + pitchSway * k;
		if (vomiting) {
			pitch += (55.0F - pitch) * 0.2F; // наклоняемся и блюём вниз
		}

		// --- спотыкания
		if (stumble > 0) {
			stumble--;
			pitch += 0.9F * k;
		} else if (k > 0.35F && RNG.nextInt(trip ? 140 : 360) == 0) {
			stumble = 14;
			stumbleDir = RNG.nextBoolean() ? 1 : -1;
		}
		// --- икота
		if (k > 0.3F && RNG.nextInt(trip ? 200 : 500) == 0) {
			pitch -= 3.0F;
		}
		p.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));

		// --- шатание вбок (перпендикулярно взгляду)
		float yawRad = p.getYRot() * ((float) Math.PI / 180.0F);
		double rx = -Math.cos(yawRad);
		double rz = -Math.sin(yawRad);
		double side = (Math.sin(t * 0.055) + Math.sin(t * 0.027 + 2.0)) * 0.010 * k * (1.0 + 0.8 * tripBoost);
		if (stumble > 0) {
			side += stumbleDir * 0.05 * k;
		}
		Vec3 d = p.getDeltaMovement();
		double vx = d.x + rx * side;
		double vz = d.z + rz * side;

		// --- инерция: пьяного «несёт», он не может сразу остановиться
		if (p.onGround()) {
			double a = 0.30 * k + 0.10 * tripBoost;
			vx += lastVx * a;
			vz += lastVz * a;
		}
		double hs = vx * vx + vz * vz;
		if (hs > 0.16) {
			double sc = Math.sqrt(0.16 / hs);
			vx *= sc;
			vz *= sc;
		}
		p.setDeltaMovement(vx, d.y, vz);
		lastVx = vx;
		lastVz = vz;
	}
}
