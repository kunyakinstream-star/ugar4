package com.ugar.client;

import com.ugar.UgarMod;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;

/**
 * Включение/выключение экранного пост-эффекта (шейдер «плывущих следов»).
 * В Minecraft 26.x нет публичного метода для этого, поэтому вызываем его через рефлексию
 * (имена в игре не обфусцированы). Если метод не найден — просто ничего не происходит.
 */
final class PostFx {
	private static Method setMethod;
	private static Method clearMethod;
	private static boolean broken;

	private PostFx() {
	}

	static void set(Identifier id) {
		if (broken) {
			return;
		}
		try {
			if (setMethod == null) {
				setMethod = GameRenderer.class.getDeclaredMethod("setPostEffect", Identifier.class);
				setMethod.setAccessible(true);
			}
			setMethod.invoke(Minecraft.getInstance().gameRenderer, id);
		} catch (Throwable t) {
			broken = true;
			UgarMod.LOGGER.warn("UGAR: не удалось включить экранный эффект {} (следы отключены): {}", id, t.toString());
		}
	}

	static void clear() {
		if (broken) {
			return;
		}
		try {
			if (clearMethod == null) {
				clearMethod = GameRenderer.class.getDeclaredMethod("clearPostEffect");
				clearMethod.setAccessible(true);
			}
			clearMethod.invoke(Minecraft.getInstance().gameRenderer);
		} catch (Throwable t) {
			broken = true;
			UgarMod.LOGGER.warn("UGAR: не удалось выключить экранный эффект: {}", t.toString());
		}
	}
}
