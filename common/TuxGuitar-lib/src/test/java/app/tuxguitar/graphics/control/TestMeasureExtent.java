package app.tuxguitar.graphics.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGVoice;

/**
 * Pins the vertical extent of a measure on the score (TGMeasureImpl.getMinY / getMaxY): it grows to hold a note
 * outside the staff, and the stem of a note reaching outside the staff, with a margin of 2 past the stem.
 *
 * The measure opens with one quarter note, then rests; the lines of the staff go from 0 (top) to 28. Rests end at
 * 20.222221, which is the least a measure with rests reaches down. A result is "y of the note: minY..maxY".
 */
public class TestMeasureExtent {

	private static final int HIGH_E = 1;
	private static final int LOW_E = 6;

	private static String extent(int stem, int string, int fret) {
		LayoutHarness harness = new LayoutHarness();
		TGNoteImpl note = harness.note(0, TGDuration.QUARTER, 0, string, fret);
		note.getVoice().setDirection(stem);
		harness.update(LayoutHarness.SCORE);
		return note.getScorePosY() + ": " + harness.measure().getMinY() + ".." + harness.measure().getMaxY();
	}

	@Test
	public void aStemUpReachesAboveItsNote() {
		assertEquals("-7.0: -33.5..20.222221", extent(TGVoice.DIRECTION_UP, HIGH_E, 3));
		assertEquals("21.0: -5.5..21.0", extent(TGVoice.DIRECTION_UP, LOW_E, 13));
		assertEquals("49.0: 0.0..49.0", extent(TGVoice.DIRECTION_UP, LOW_E, 0));
	}

	@Test
	public void aStemUpEndingOnTheTopLineNeedsNoRoom() {
		assertEquals("24.5: 0.0..24.5", extent(TGVoice.DIRECTION_UP, LOW_E, 12));
	}

	@Test
	public void aStemDownReachesBelowItsNote() {
		assertEquals("-24.5: -24.5..20.222221", extent(TGVoice.DIRECTION_DOWN, HIGH_E, 12));
		assertEquals("-3.5: -3.5..29.125", extent(TGVoice.DIRECTION_DOWN, HIGH_E, 1));
		assertEquals("49.0: 0.0..81.625", extent(TGVoice.DIRECTION_DOWN, LOW_E, 0));
	}
}
