package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A played note: its times, its pitch moment by moment, its loudness, and whether its pitch is the contour's.
 */
public class TestPlayedNote {

	@Test
	public void aNoteGivenOnlyItsPitchIsAFineNoteAtFullLoudness() {
		TGPlayedNote note = new TGPlayedNote(1.0, 1.5, new double[] {6400, 6420, 6410});
		assertEquals("1.0 1.5 0.5 6410.0 6400.0 6420.0 6400.0 1.0 false", note.getStart() + " " + note.getEnd() + " " + note.getHeld() + " " + note.getPitch() + " "
			+ note.getStartPitch() + " " + note.getFurthest(true) + " " + note.getFurthest(false) + " " + note.getLoudness() + " " + note.isContour());
	}

	@Test
	public void aContourNoteKeepsItsLoudnessAndGivesAFineNoteWithAnotherPitch() {
		double[] cents = {6366.7, 6366.7};
		TGPlayedNote contour = new TGPlayedNote(1.0, 1.5, cents, 0.3, true);
		cents[0] = 0;
		assertTrue(contour.isContour());
		assertEquals(0.3, contour.getLoudness());
		assertEquals(6366.7, contour.getStartPitch());
		TGPlayedNote fine = contour.withPitch(new double[] {6380, 6382});
		assertFalse(fine.isContour());
		assertArrayEquals(new double[] {1.0, 1.5, 0.3, 6381}, new double[] {fine.getStart(), fine.getEnd(), fine.getLoudness(), fine.getPitch()});
		assertThrows(IllegalArgumentException.class, () -> new TGPlayedNote(0, 1, new double[0], 1, false));
	}
}
