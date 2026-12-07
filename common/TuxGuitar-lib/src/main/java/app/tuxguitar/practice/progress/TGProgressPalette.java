package app.tuxguitar.practice.progress;

import java.util.EnumMap;
import java.util.Map;

import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * The colours of what Progress shows, by role, for a light and for a dark background, each 0xRRGGBB. The bands run
 * from green (1, strong) over yellow to red (5, weak) and are the same on both backgrounds; red and green are not told
 * apart by everyone, so a band is never said by its colour alone: its number is written on it (in the text colour its
 * role takes, onBand) and the legend says it. The trend's series are three hues that stay apart for colour-blind
 * readers, stepped for each background. An app may take the background and the texts' colour from its own theme and
 * the rest from here, by whether that background is dark.
 */
public final class TGProgressPalette {

	private static final Map<Role, int[]> COLOURS = new EnumMap<Role, int[]>(Role.class);

	static {
		// light, dark
		COLOURS.put(Role.SURFACE, new int[] {0xffffff, 0x191919});
		COLOURS.put(Role.INK, new int[] {0x191919, 0xefefef});
		COLOURS.put(Role.MUTED, new int[] {0x666666, 0x9c9c9c});
		COLOURS.put(Role.GRID, new int[] {0xe7e7e7, 0x303030});
		COLOURS.put(Role.AXIS, new int[] {0xc2c2c2, 0x474747});
		COLOURS.put(Role.NEVER, new int[] {0xefefef, 0x383838});
		COLOURS.put(Role.BAND_1, new int[] {0x006c10, 0x006c10});
		COLOURS.put(Role.BAND_2, new int[] {0x0aac23, 0x0aac23});
		COLOURS.put(Role.BAND_3, new int[] {0xfbb315, 0xfbb315});
		COLOURS.put(Role.BAND_4, new int[] {0xf18a59, 0xf18a59});
		COLOURS.put(Role.BAND_5, new int[] {0xdc3c3d, 0xdc3c3d});
		COLOURS.put(Role.ON_DARK, new int[] {0xffffff, 0xffffff});
		COLOURS.put(Role.ON_LIGHT, new int[] {0x0b0b0b, 0x0b0b0b});
		COLOURS.put(Role.SCORE, new int[] {0x257de0, 0x338ced});
		COLOURS.put(Role.TEMPO, new int[] {0xf47230, 0xe76624});
		COLOURS.put(Role.MINUTES, new int[] {0x00b894, 0x00a888});
	}

	// the bands' roles, 1 to 5, and the role of the text written on each
	private static final Role[] BANDS = {Role.BAND_1, Role.BAND_2, Role.BAND_3, Role.BAND_4, Role.BAND_5};
	private static final Role[] ON_BANDS = {Role.ON_DARK, Role.ON_DARK, Role.ON_LIGHT, Role.ON_LIGHT, Role.ON_DARK};

	private TGProgressPalette() {
	}

	// the role's colour (0xRRGGBB) on a dark or a light background
	public static int rgb(Role role, boolean dark) {
		return COLOURS.get(role)[dark ? 1 : 0];
	}

	// whether a background of that colour (0xRRGGBB) is a dark one: by its luminance
	public static boolean isDark(int rgb) {
		return (2126 * ((rgb >> 16) & 0xff) + 7152 * ((rgb >> 8) & 0xff) + 722 * (rgb & 0xff) < 1275000);
	}

	// the role of a band, 1 to 5; of a measure never scored for TGProgressMap.NEVER
	static Role band(int band) {
		return (band == TGProgressMap.NEVER ? Role.NEVER : BANDS[band - 1]);
	}

	// the role of what is written on a band's fill
	static Role onBand(int band) {
		return ON_BANDS[band - 1];
	}
}
