package app.tuxguitar.practice.progress;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.progress.TGProgressMark.Align;
import app.tuxguitar.practice.progress.TGProgressMark.Kind;
import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * The marks Progress is painted from (TGProgressMark) and their colours by role (TGProgressPalette): what an app reads
 * of each kind of mark, and a colour per role for a light and for a dark background.
 */
public class TestProgressMarks {

	@Test
	public void aFillAndAFrameAreARectangle() {
		TGProgressMark fill = TGProgressMark.fill(Role.BAND_4, 36, 4, 28, 24);
		TGProgressMark frame = TGProgressMark.frame(Role.INK, 35, 3.5f, 30, 26);
		assertEquals("FILL BAND_4 36.0 4.0 28.0 24.0 null null", fill.getKind() + " " + fill.getRole() + " " + fill.getX() + " " + fill.getY() + " " + fill.getWidth() + " "
			+ fill.getHeight() + " " + fill.getText() + " " + fill.getAlign());
		assertEquals("FILL BAND_4 36,4 28x24 | FRAME INK 35,3.5 30x26", fill + " | " + frame);
		assertEquals(Kind.FRAME, frame.getKind());
	}

	// what made the path can change its points after, and what reads them too: the path stays
	@Test
	public void aPathGoesThroughItsPoints() {
		float[] points = {40, 10, 60, 20.25f, 80, 5};
		TGProgressMark path = TGProgressMark.path(Role.SCORE, points);
		points[0] = 0;
		path.getPoints()[1] = 0;
		assertArrayEquals(new float[] {40, 10, 60, 20.25f, 80, 5}, path.getPoints());
		assertEquals("PATH SCORE 40,10 60,20.3 80,5", path.toString());
	}

	@Test
	public void aDotHasACentreAndADiameter() {
		TGProgressMark dot = TGProgressMark.dot(Role.TEMPO, 40, 10, 8);
		assertEquals("DOT 40.0 10.0 8.0", dot.getKind() + " " + dot.getX() + " " + dot.getY() + " " + dot.getWidth());
		assertEquals("DOT TEMPO 40,10 8", dot.toString());
	}

	@Test
	public void aTextLiesAcrossItsPointAsItsAlignSays() {
		TGProgressMark text = TGProgressMark.text(Role.ON_DARK, "4", 50, 16, Align.MIDDLE);
		assertEquals("TEXT 4 MIDDLE 50.0 16.0", text.getKind() + " " + text.getText() + " " + text.getAlign() + " " + text.getX() + " " + text.getY());
		assertEquals("TEXT ON_DARK '4' 50,16 MIDDLE", text.toString());
	}

	private static String hex(Role role, boolean dark) {
		return String.format("%06x", TGProgressPalette.rgb(role, dark));
	}

	@Test
	public void everyRoleHasAColourOnALightAndOnADarkBackground() {
		assertEquals("ffffff 191919 666666 e7e7e7 c2c2c2 efefef 006c10 0aac23 fbb315 f18a59 dc3c3d ffffff 0b0b0b 257de0 f47230 00b894",
			Arrays.stream(Role.values()).map(role -> hex(role, false)).collect(Collectors.joining(" ")));
		assertEquals("191919 efefef 9c9c9c 303030 474747 383838 006c10 0aac23 fbb315 f18a59 dc3c3d ffffff 0b0b0b 338ced e76624 00a888",
			Arrays.stream(Role.values()).map(role -> hex(role, true)).collect(Collectors.joining(" ")));
	}

	// a band's number is written in white on the dark fills, near black on the light ones
	@Test
	public void eachBandHasItsFillAndTheColourWrittenOnIt() {
		assertEquals("NEVER, BAND_1 ON_DARK, BAND_2 ON_DARK, BAND_3 ON_LIGHT, BAND_4 ON_LIGHT, BAND_5 ON_DARK", TGProgressPalette.band(TGProgressMap.NEVER) + ", "
			+ java.util.stream.IntStream.rangeClosed(1, 5).mapToObj(band -> TGProgressPalette.band(band) + " " + TGProgressPalette.onBand(band)).collect(Collectors.joining(", ")));
	}

	// by luminance: green weighs most, blue least; mid grey is the edge
	@Test
	public void aBackgroundIsDarkByItsLuminance() {
		assertEquals("true true false false", TGProgressPalette.isDark(0x191919) + " " + TGProgressPalette.isDark(0x7f7f7f) + " " + TGProgressPalette.isDark(0x808080) + " "
			+ TGProgressPalette.isDark(0xffffff));
		assertEquals("false true true false", TGProgressPalette.isDark(0x00ff00) + " " + TGProgressPalette.isDark(0x0000ff) + " " + TGProgressPalette.isDark(0xff0000) + " "
			+ TGProgressPalette.isDark(0xffff00));
		assertNotEquals(TGProgressPalette.isDark(0x00b400), TGProgressPalette.isDark(0x00b200));
		// 0x0da371 lies exactly half way between black and white, and half way is not dark
		assertEquals("false true", TGProgressPalette.isDark(0x0da371) + " " + TGProgressPalette.isDark(0x0da370));
	}
}
