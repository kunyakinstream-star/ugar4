package com.ugar.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Общие мелочи для боя Диева и его прислужников. */
public final class Combat {
	private Combat() {
	}

	/** Ближайший живой игрок (в том числе в творческом режиме, но не наблюдатель). */
	public static ServerPlayer nearestPlayer(ServerLevel level, Entity from, double range) {
		ServerPlayer best = null;
		double bestDist = range * range;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) {
				continue;
			}
			double d = p.distanceToSqr(from);
			if (d < bestDist) {
				bestDist = d;
				best = p;
			}
		}
		return best;
	}

	/** Луч из частиц от точки A к точке B. */
	public static void beam(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, int points) {
		for (int i = 0; i <= points; i++) {
			double t = i / (double) points;
			level.sendParticles(particle,
					from.x + (to.x - from.x) * t,
					from.y + (to.y - from.y) * t,
					from.z + (to.z - from.z) * t,
					1, 0.05, 0.05, 0.05, 0.0);
		}
	}
}
