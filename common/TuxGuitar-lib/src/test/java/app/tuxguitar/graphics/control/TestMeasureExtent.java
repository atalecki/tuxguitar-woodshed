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

	// each fret on the string, one per line
	private static String extents(int stem, int string, int... frets) {
		StringBuilder extents = new StringBuilder();
		for (int fret : frets) {
			extents.append(extent(stem, string, fret)).append('\n');
		}
		return extents.toString();
	}

	@Test
	public void theMeasureHoldsItsNoteAndTheStemReachingAboveOrBelowIt() {
		assertEquals(""
			+ "stem up\n"
			+ "-7.0: -33.5..20.222221\n"
			+ "49.0: 0.0..49.0\n"
			+ "21.0: -5.5..21.0\n"
			// a stem ending on the top line needs no room
			+ "24.5: 0.0..24.5\n"
			+ "stem down\n"
			+ "-24.5: -24.5..20.222221\n"
			+ "-3.5: -3.5..29.125\n"
			+ "49.0: 0.0..81.625\n"
			, "stem up\n" + extents(TGVoice.DIRECTION_UP, HIGH_E, 3) + extents(TGVoice.DIRECTION_UP, LOW_E, 0, 13, 12)
			+ "stem down\n" + extents(TGVoice.DIRECTION_DOWN, HIGH_E, 12, 1) + extents(TGVoice.DIRECTION_DOWN, LOW_E, 0));
	}

	@Test
	public void aStemDownEndingWhereTheMeasureAlreadyReachesAddsNoMargin() {
		// two notes one step (half a line spacing, 2) apart: the stem of the lower one ends at the margin of the other's
		LayoutHarness harness = new LayoutHarness();
		harness.styles.setScoreLineSpacing(4);
		TGNoteImpl upper = harness.note(0, TGDuration.QUARTER, 0, HIGH_E, 1);
		TGNoteImpl lower = harness.note(0, TGDuration.QUARTER, 0, 2, 5);
		upper.getVoice().setDirection(TGVoice.DIRECTION_DOWN);
		harness.update(LayoutHarness.SCORE);

		assertEquals("-2.0 0.0: 17.5", upper.getScorePosY() + " " + lower.getScorePosY() + ": " + harness.measure().getMaxY());
	}
}
