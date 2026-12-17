package com.ugar;

/** Тайминги трипа — общие для сервера и клиента. */
public final class UgarConstants {
	public static final int TRIP_LENGTH = 1500;                       // 75 секунд
	public static final int[] VOMIT_STARTS = {40, 260, 520, 800, 1080, 1330};
	public static final int VOMIT_LENGTH = 40;
	public static final int[] MICROSLEEPS = {420, 820, 1220};         // «провалы» — глаза закрываются сами
	public static final int MICROSLEEP_LENGTH = 40;

	private UgarConstants() {
	}

	public static boolean isVomiting(int tripAge) {
		for (int s : VOMIT_STARTS) {
			if (tripAge >= s && tripAge < s + VOMIT_LENGTH) {
				return true;
			}
		}
		return false;
	}

	public static boolean isMicrosleep(int tripAge) {
		for (int s : MICROSLEEPS) {
			if (tripAge >= s && tripAge < s + MICROSLEEP_LENGTH) {
				return true;
			}
		}
		return false;
	}
}
