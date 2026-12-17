package com.ugar.client;

import com.ugar.UgarConstants;
import net.minecraft.util.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * Шкала «УГАР» (слева сверху): панель с золотой рамкой, переливающаяся жидкость, пузырьки,
 * деления, пять бутылок-«порций» и название стадии опьянения. Плюс нейтральные эффекты зрения:
 * тяжёлые веки и затемнение по краям (без цветных вспышек).
 */
public final class UgarHud {
	private UgarHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		boolean trip = UgarClientState.tripping();
		float level = UgarClientState.level;
		float lid = UgarClientState.eyelid;
		if (level <= 0.05F && !trip && lid < 0.004F && UgarClientState.displayLevel < 0.2F) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth();
		int h = mc.getWindow().getGuiScaledHeight();
		long ms = Util.getMillis();

		float diff = level - UgarClientState.displayLevel;
		UgarClientState.displayLevel = Math.abs(diff) < 0.05F ? level : UgarClientState.displayLevel + diff * 0.08F;
		float shown = UgarClientState.displayLevel;
		float k = UgarClientState.intensity();

		drawVision(g, w, h, k, lid, trip);
		if (level > 0.05F || trip || shown > 0.2F) {
			drawGauge(g, mc, ms, shown, level, trip);
		}
	}

	// ------------------------------------------------------------------ зрение

	private static void drawVision(GuiGraphicsExtractor g, int w, int h, float k, float lid, boolean trip) {
		if (k > 0.05F) { // затемнение по краям
			int steps = 14;
			int vig = (int) (k * (trip ? 170.0F : 100.0F));
			for (int i = 0; i < steps; i++) {
				int a = (int) (vig * (1.0F - i / (float) steps));
				int col = a << 24;
				g.fill(i * 6, 0, i * 6 + 6, h, col);
				g.fill(w - i * 6 - 6, 0, w - i * 6, h, col);
			}
		}
		if (lid > 0.004F) { // веки
			int lidH = (int) (h * lid);
			int solid = (int) (lidH * 0.7F);
			int soft = lidH + (int) (h * 0.05F);
			g.fill(0, 0, w, solid, 0xFF000000);
			g.fillGradient(0, solid, w, soft, 0xFF000000, 0x00000000);
			g.fill(0, h - solid, w, h, 0xFF000000);
			g.fillGradient(0, h - soft, w, h - solid, 0x00000000, 0xFF000000);
		}
	}

	// ------------------------------------------------------------------ шкала

	private static void drawGauge(GuiGraphicsExtractor g, Minecraft mc, long ms, float shown, float level, boolean trip) {
		int px = 12;
		int py = 12;
		if (trip) { // во время трипа панель слегка дрожит
			px += (int) (Math.sin(ms / 45.0) * 1.5);
			py += (int) (Math.cos(ms / 61.0) * 1.5);
		}
		int pw = 158;
		int ph = 50;
		boolean pulse = trip && (ms / 300L) % 2L == 0L;
		int border = pulse ? 0xFFE03030 : 0xFFB8863B;

		g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, border);
		g.fill(px, py, px + pw, py + ph, 0xE6120C06);
		g.fill(px + 1, py + 1, px + pw - 1, py + 2, 0x30FFFFFF);

		g.text(mc.font, "УГАР", px + 7, py + 5, 0xFFF2C14E, true);
		String stage = stageName(level, trip);
		g.text(mc.font, stage, px + pw - 7 - mc.font.width(stage), py + 5, stageColor(level, trip), true);

		// полоса
		int bx = px + 7;
		int by = py + 17;
		int bw = pw - 14;
		int bh = 10;
		g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF000000);
		g.fill(bx, by, bx + bw, by + bh, 0xFF2A1C10);
		int fw = (int) (bw * Mth.clamp(shown, 0.0F, 100.0F) / 100.0F);
		for (int i = 0; i < fw; i++) {
			float f = i / (float) bw;
			float wave = 0.86F + 0.14F * (float) Math.sin(i * 0.35 - ms / 180.0);
			g.fill(bx + i, by, bx + i + 1, by + bh, scale(gradient(f), wave));
		}
		if (fw > 0) {
			g.fill(bx, by, bx + fw, by + 1, 0x55FFFFFF);
			g.fill(bx + fw - 1, by, bx + fw, by + bh, 0xFFFFF2B0);
		}
		for (int m = 1; m < 5; m++) {
			int tx = bx + bw * m / 5;
			g.fill(tx, by, tx + 1, by + bh, 0x90000000);
		}
		if (fw > 6) { // пузырьки
			for (int i = 0; i < 7; i++) {
				int bxp = bx + (int) ((i * 29L + ms / 45L) % fw);
				int byp = by + bh - 2 - (int) ((ms / 70L + i * 5L) % (bh - 2));
				g.fill(bxp, byp, bxp + 1, byp + 1, 0xB0FFFFFF);
			}
		}

		// пять бутылок-порций
		for (int i = 0; i < 5; i++) {
			float f = Mth.clamp((shown - i * 20.0F) / 20.0F, 0.0F, 1.0F);
			drawBottle(g, px + 7 + i * 14, py + 31, f, trip, ms);
		}

		String right;
		if (trip) {
			int secs = Math.max(0, (UgarClientState.tripLength - UgarClientState.tripAge) / 20);
			right = (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
		} else {
			right = (int) shown + "%";
		}
		g.text(mc.font, right, px + pw - 7 - mc.font.width(right), py + 35, 0xFFFFFFFF, true);
	}

	private static void drawBottle(GuiGraphicsExtractor g, int x, int y, float f, boolean trip, long ms) {
		int glass = 0xFF3B3B1C;
		g.fill(x + 2, y - 1, x + 4, y, 0xFFE8DDB5);       // пробка
		g.fill(x + 2, y, x + 4, y + 3, glass);            // горлышко
		g.fill(x, y + 3, x + 6, y + 12, glass);           // корпус
		int liquid = Math.round(f * 7.0F);
		if (liquid > 0) {
			int col = (trip && f >= 1.0F && (ms / 250L) % 2L == 0L) ? 0xFFE03030 : 0xFFE2B73C;
			g.fill(x + 1, y + 11 - liquid, x + 5, y + 11, col);
			g.fill(x + 1, y + 11 - liquid, x + 5, y + 12 - liquid, 0xFFFFE890);
		}
		g.fill(x + 1, y + 7, x + 5, y + 9, 0x66E6D9A8);   // этикетка
		g.fill(x + 1, y + 4, x + 2, y + 8, 0x30FFFFFF);   // блик
	}

	private static String stageName(float level, boolean trip) {
		if (trip) {
			return "УГАР!";
		}
		if (level < 20.0F) {
			return "Трезв";
		}
		if (level < 40.0F) {
			return "Навеселе";
		}
		if (level < 60.0F) {
			return "Подвыпил";
		}
		if (level < 80.0F) {
			return "Пьян";
		}
		return "Вдрызг";
	}

	private static int stageColor(float level, boolean trip) {
		if (trip) {
			return 0xFFFF5555;
		}
		if (level < 20.0F) {
			return 0xFFA8E06C;
		}
		if (level < 40.0F) {
			return 0xFFE8D45A;
		}
		if (level < 60.0F) {
			return 0xFFF5A53A;
		}
		return 0xFFF06A3A;
	}

	/** Золотой → оранжевый → красный. */
	private static int gradient(float f) {
		f = Mth.clamp(f, 0.0F, 1.0F);
		int r;
		int gr;
		int b;
		if (f < 0.5F) {
			float t = f / 0.5F;
			r = lerp(0xE8, 0xF0, t);
			gr = lerp(0xC5, 0x8A, t);
			b = lerp(0x47, 0x24, t);
		} else {
			float t = (f - 0.5F) / 0.5F;
			r = lerp(0xF0, 0xD8, t);
			gr = lerp(0x8A, 0x28, t);
			b = lerp(0x24, 0x1E, t);
		}
		return 0xFF000000 | (r << 16) | (gr << 8) | b;
	}

	private static int lerp(int a, int b, float t) {
		return (int) (a + (b - a) * t);
	}

	private static int scale(int argb, float f) {
		int r = Mth.clamp((int) (((argb >> 16) & 0xFF) * f), 0, 255);
		int gr = Mth.clamp((int) (((argb >> 8) & 0xFF) * f), 0, 255);
		int b = Mth.clamp((int) ((argb & 0xFF) * f), 0, 255);
		return 0xFF000000 | (r << 16) | (gr << 8) | b;
	}
}
