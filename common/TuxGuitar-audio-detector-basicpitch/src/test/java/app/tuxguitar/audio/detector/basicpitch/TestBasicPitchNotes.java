package app.tuxguitar.audio.detector.basicpitch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * Basic Pitch's note creation on hand-made model outputs of 100 frames: notes from onsets, how long they last, notes
 * too short, inferred onsets, the melodia trick, clearing neighbours, the pitch contour and the times of frames.
 */
public class TestBasicPitchNotes {

	private static final int FRAMES = 100;

	private final float[][] frames = new float[FRAMES][TGBasicPitchNotes.NOTES];
	private final float[][] onsets = new float[FRAMES][TGBasicPitchNotes.NOTES];
	private final float[][] contours = new float[FRAMES][TGBasicPitchNotes.CONTOUR_BINS];

	// the note's frames on at the level, from a frame to before another
	private void on(int note, int from, int to, float level) {
		for (int frame = from; frame < to; frame++) {
			frames[frame][note] = level;
		}
	}

	private String events() {
		return TGBasicPitchNotes.events(frames, onsets).stream().map(event -> event.start + "-" + event.end + " " + event.pitch).collect(Collectors.joining(", "));
	}

	@Test
	public void aNoteStartsAtAnOnsetAndLastsWhileItsFramesAreOn() {
		on(40, 10, 41, 0.8f);
		onsets[10][40] = 0.9f;
		assertEquals("10-41 61", events());
	}

	// the dips (to 0.29) and the rises after them are too small to infer onsets from; what is left of note 30 after its
	// dip is the melodia trick's
	@Test
	public void aDipShorterThanElevenFramesDoesNotEndANoteOneOfElevenDoes() {
		on(40, 10, 60, 0.5f);
		on(40, 30, 40, 0.29f);
		on(30, 10, 60, 0.5f);
		on(30, 30, 41, 0.29f);
		onsets[10][40] = 0.9f;
		onsets[10][30] = 0.9f;
		assertEquals("10-60 61, 10-30 51, 41-59 51", events());
	}

	// frames that rise sharply are onsets too: each part after a dip to nothing starts a note of its own, latest first
	@Test
	public void aRiseAfterADipStartsANoteOfItsOwn() {
		on(40, 10, 30, 0.8f);
		on(40, 40, 60, 0.8f);
		onsets[10][40] = 0.9f;
		assertEquals("40-60 61, 10-30 61", events());
	}

	@Test
	public void aNoteOfElevenFramesOrFewerIsDroppedOneOfTwelveIsKept() {
		on(40, 10, 21, 0.8f);
		onsets[10][40] = 0.9f;
		on(20, 10, 22, 0.8f);
		onsets[10][20] = 0.9f;
		assertEquals("10-22 41", events());
	}

	@Test
	public void anOnsetBelowTheThresholdOrNotAPeakStartsNoNote() {
		on(40, 10, 41, 0.29f);
		onsets[10][40] = 0.49f;
		onsets[30][50] = 0.9f;
		onsets[31][50] = 0.9f;
		onsets[0][60] = 0.9f;
		onsets[99][61] = 0.9f;
		assertEquals("", events());
	}

	@Test
	public void theOnsetsThatPeakAreTheLatestFirstThenTheHighestNote() {
		onsets[10][40] = 0.9f;
		onsets[10][41] = 0.5f;
		onsets[20][2] = 0.6f;
		onsets[30][1] = 0.4f;
		assertEquals("20 2, 10 41, 10 40", TGBasicPitchNotes.peaks(onsets).stream().map(peak -> peak[0] + " " + peak[1]).collect(Collectors.joining(", ")));
	}

	@Test
	public void framesThatRiseSharplyAreOnsetsScaledToTheLargestOnset() {
		on(40, 10, 41, 0.8f);
		onsets[50][10] = 0.6f;
		float[][] inferred = TGBasicPitchNotes.inferredOnsets(onsets, frames);
		assertEquals(0.6f, inferred[10][40], 1e-6);
		assertEquals(0, inferred[11][40]);
		assertEquals(0.6f, inferred[50][10]);
		on(41, 1, 41, 0.8f);
		assertEquals(0, TGBasicPitchNotes.inferredOnsets(onsets, frames)[1][41]);
	}

	@Test
	public void aRiseIsTheSmallerOfThoseOverOneAndTwoFrames() {
		frames[10][40] = 0.2f;
		frames[11][40] = 0.6f;
		frames[12][40] = 0.7f;
		onsets[50][10] = 0.4f;
		float[][] inferred = TGBasicPitchNotes.inferredOnsets(onsets, frames);
		assertEquals(0.2f, inferred[10][40], 1e-6);
		assertEquals(0.4f, inferred[11][40], 1e-6);
		assertEquals(0.1f, inferred[12][40], 1e-6);
	}

	// Basic Pitch divides by the largest rise: with frames that never rise every onset is lost (NaN), so only the
	// melodia trick finds notes (pinned as Basic Pitch does it)
	@Test
	public void withFramesThatNeverRiseOnsetsAreLost() {
		onsets[10][40] = 0.9f;
		assertEquals(Float.NaN, TGBasicPitchNotes.inferredOnsets(onsets, frames)[10][40]);
		assertEquals("", events());
	}

	@Test
	public void theMelodiaTrickMakesNotesOfTheStrongestFramesLeftBothWays() {
		on(40, 10, 41, 0.8f);
		frames[25][40] = 0.9f;
		assertEquals("10-40 61", events());
	}

	@Test
	public void theMelodiaTrickDropsNotesOfElevenFramesOrFewer() {
		on(40, 10, 22, 0.8f);
		on(30, 10, 23, 0.8f);
		assertEquals("10-22 51", events());
	}

	@Test
	public void theMelodiaTrickGoesBackToFrameZeroAndOnToTheFrameBeforeTheLast() {
		on(40, 0, 100, 0.8f);
		assertEquals("0-98 61", events());
	}

	// all four rise sharply at frame 10, so each has an onset there, the highest first: 42 clears 41, 40 clears 39
	@Test
	public void aNoteClearsItsNeighboursASemitoneEitherSide() {
		on(40, 10, 41, 0.8f);
		on(41, 10, 41, 0.7f);
		on(39, 10, 41, 0.7f);
		on(42, 10, 41, 0.7f);
		onsets[10][40] = 0.9f;
		assertEquals("10-41 63, 10-41 61", events());
	}

	@Test
	public void theLowestAndHighestNotesHaveOneNeighbour() {
		on(0, 10, 41, 0.8f);
		on(87, 10, 41, 0.8f);
		onsets[10][0] = 0.9f;
		onsets[10][87] = 0.9f;
		assertEquals("10-41 108, 10-41 21", events());
	}

	@Test
	public void aNotesPitchEachFrameIsWhereTheWeightedContourPeaksNearIt() {
		float[] contour = new float[TGBasicPitchNotes.CONTOUR_BINS];
		int centre = 3 * (61 - 21);
		contour[centre + 1] = 0.5f;
		assertEquals(1, TGBasicPitchNotes.bend(contour, 61));
		contour[centre - 10] = 0.9f;
		assertEquals(1, TGBasicPitchNotes.bend(contour, 61));
		contour[centre - 2] = 0.6f;
		assertEquals(-2, TGBasicPitchNotes.bend(contour, 61));
		contour[centre + 2] = 0.6f;
		assertEquals(-2, TGBasicPitchNotes.bend(contour, 61));
		contour[centre + 26] = 1f;
		assertEquals(-2, TGBasicPitchNotes.bend(contour, 61));
	}

	@Test
	public void atTheEdgesOfTheContourThePitchLooksOnlyWithin() {
		float[] contour = new float[TGBasicPitchNotes.CONTOUR_BINS];
		assertEquals(0, TGBasicPitchNotes.bend(contour, 21));
		contour[263] = 1f;
		assertEquals(2, TGBasicPitchNotes.bend(contour, 108));
		contour[0] = 1f;
		assertEquals(0, TGBasicPitchNotes.bend(contour, 21));
		contour[2] = 1f;
		assertEquals(0, TGBasicPitchNotes.bend(contour, 21));
		contour[1] = 1.01f;
		assertEquals(0, TGBasicPitchNotes.bend(contour, 21));
		contour[1] = 1.05f;
		assertEquals(1, TGBasicPitchNotes.bend(contour, 21));
	}

	@Test
	public void aFrameIsAtItsHopLessTheWindowOffsetOfEachWholeWindowBeforeIt() {
		assertEquals(0, TGBasicPitchNotes.time(0));
		assertEquals(256.0 / 22050, TGBasicPitchNotes.time(1), 1e-15);
		assertEquals(171 * 256.0 / 22050, TGBasicPitchNotes.time(171), 1e-15);
		assertEquals(0.0103261, TGBasicPitchNotes.WINDOW_OFFSET, 1e-7);
		assertEquals(172 * 256.0 / 22050 - TGBasicPitchNotes.WINDOW_OFFSET, TGBasicPitchNotes.time(172), 1e-15);
		assertEquals(344 * 256.0 / 22050 - 2 * TGBasicPitchNotes.WINDOW_OFFSET, TGBasicPitchNotes.time(344), 1e-15);
	}

	@Test
	public void theNotesAreInSecondsWithTheirPitchEachFrameInCentsInTheOrderTheyStart() {
		on(40, 30, 61, 0.8f);
		onsets[30][40] = 0.9f;
		on(20, 10, 41, 0.8f);
		onsets[10][20] = 0.9f;
		for (int frame = 30; frame < 61; frame++) {
			contours[frame][3 * 40 - frame / 45] = 0.9f;
		}
		for (int frame = 10; frame < 41; frame++) {
			contours[frame][3 * 20] = 0.9f;
		}
		List<TGPlayedNote> notes = TGBasicPitchNotes.notes(new TGPitchOutput(frames, onsets, contours));
		assertEquals(2, notes.size());
		assertEquals(TGBasicPitchNotes.time(10), notes.get(0).getStart());
		assertEquals(TGBasicPitchNotes.time(41), notes.get(0).getEnd());
		assertEquals(4100 - 100.0 / 3, notes.get(0).getStartPitch(), 1e-9);
		assertEquals(0.8, notes.get(0).getLoudness(), 1e-6);
		assertTrue(notes.get(0).isContour());
		assertEquals(TGBasicPitchNotes.time(30), notes.get(1).getStart());
		assertEquals(6100 - 100.0 / 3, notes.get(1).getStartPitch(), 1e-9);
		assertEquals(6100 - 200.0 / 3, notes.get(1).getPitch(), 1e-9);
		assertArrayEquals(new double[] {6100 - 100.0 / 3, 6100 - 200.0 / 3}, new double[] {notes.get(1).getFurthest(true), notes.get(1).getFurthest(false)}, 1e-9);
	}
	@Test
	public void aRiseCountsForTheLowestNoteAndEveryOnsetIsKeptFromFrameZero() {
		on(0, 10, 41, 0.5f);
		onsets[0][5] = 0.3f;
		onsets[50][10] = 0.5f;
		float[][] inferred = TGBasicPitchNotes.inferredOnsets(onsets, frames);
		assertEquals(0.5f, inferred[10][0], 1e-6);
		assertEquals(0.3f, inferred[0][5]);
	}

	@Test
	public void aRiseIsMeasuredAgainstTheFramesBefore() {
		frames[10][40] = 0.2f;
		frames[11][40] = 0.6f;
		frames[12][40] = 0.7f;
		onsets[50][10] = 0.6f;
		float[][] inferred = TGBasicPitchNotes.inferredOnsets(onsets, frames);
		assertEquals("0.3 0.6 0.15", Math.round(inferred[10][40] * 100) / 100.0 + " " + Math.round(inferred[11][40] * 100) / 100.0 + " " + Math.round(inferred[12][40] * 100) / 100.0);
	}

	@Test
	public void anOnsetPeaksOnlyAboveTheFrameBeforeAndTheFrameAfter() {
		onsets[20][40] = 0.8f;
		onsets[21][40] = 0.7f;
		onsets[22][40] = 0.6f;
		onsets[20][50] = 0.6f;
		onsets[21][50] = 0.7f;
		onsets[22][50] = 0.8f;
		onsets[30][60] = 0.9f;
		onsets[31][60] = 0.9f;
		onsets[1][70] = 0.9f;
		assertEquals("22 50, 20 40, 1 70", TGBasicPitchNotes.peaks(onsets).stream().map(peak -> peak[0] + " " + peak[1]).collect(Collectors.joining(", ")));
	}

	@Test
	public void aFrameAtTheThresholdIsOn() {
		on(40, 10, 21, 0.8f);
		on(40, 21, 41, TGBasicPitchNotes.FRAME_THRESHOLD);
		onsets[10][40] = 0.9f;
		assertEquals("10-41 61", events());
	}

	@Test
	public void framesAtTheThresholdAloneMakeNoNoteButAreFollowedBothWays() {
		on(40, 10, 41, TGBasicPitchNotes.FRAME_THRESHOLD);
		assertEquals("", events());
		on(50, 5, 30, TGBasicPitchNotes.FRAME_THRESHOLD);
		on(50, 30, 41, 0.8f);
		frames[35][50] = 0.9f;
		assertEquals("5-40 71", events());
	}

	@Test
	public void theMelodiaTrickStopsBeforeFrameZeroGoingBack() {
		on(40, 0, 41, 0.8f);
		frames[20][40] = 0.9f;
		assertEquals("1-40 61", events());
	}

	@Test
	public void theMelodiaTrickFromTheLastFrameEndsThere() {
		on(40, 85, 100, 0.8f);
		frames[99][40] = 0.9f;
		assertEquals("85-99 61", events());
	}

	@Test
	public void theMelodiaTrickFromANotesLastFrameEndsThere() {
		on(40, 10, 31, 0.8f);
		frames[30][40] = 0.9f;
		assertEquals("10-30 61", events());
	}

	@Test
	public void goingBackADipOfElevenFramesEndsTheMelodiaNote() {
		on(40, 10, 61, 0.5f);
		on(40, 30, 41, 0.29f);
		frames[50][40] = 0.9f;
		assertEquals("41-60 61, 10-29 61", events());
	}

	@Test
	public void aNoteClearsTheNoteASemitoneAbove() {
		on(40, 10, 41, 0.8f);
		on(41, 0, 41, 0.7f);
		onsets[10][40] = 0.9f;
		assertEquals("10-41 61", events());
	}

	@Test
	public void theStrongestFrameIsTheFirstOfEqualsFromFrameZeroAndTheLowestNote() {
		on(0, 0, 31, 0.8f);
		on(1, 0, 31, 0.8f);
		assertEquals("0-30 21", events());
	}

	@Test
	public void theLowestNoteIsFoundByTheMelodiaTrick() {
		on(0, 10, 41, 0.8f);
		assertEquals("10-40 21", events());
	}

	@Test
	public void theMelodiaTrickTakesTheStrongestFirst() {
		on(5, 10, 31, 0.9f);
		on(60, 50, 81, 0.5f);
		assertEquals("10-30 26, 50-80 81", events());
	}

	@Test
	public void thePitchLooksUpTo25ThirdsOfASemitoneEitherWay() {
		float[] contour = new float[TGBasicPitchNotes.CONTOUR_BINS];
		int centre = 3 * (61 - 21);
		contour[centre + 25] = 1f;
		assertEquals(25, TGBasicPitchNotes.bend(contour, 61));
		contour[centre - 25] = 2f;
		assertEquals(-25, TGBasicPitchNotes.bend(contour, 61));
	}
	@Test
	public void aRiseOverOneFrameAfterAFallIsTheRiseOverTwo() {
		frames[20][41] = 0.5f;
		frames[21][41] = 0.1f;
		frames[22][41] = 0.6f;
		onsets[50][10] = 0.5f;
		float[][] inferred = TGBasicPitchNotes.inferredOnsets(onsets, frames);
		assertEquals(0.1f, inferred[22][41], 1e-6);
	}
	@Test
	public void aNotesLoudnessIsTheMeanOfItsOwnFrames() {
		on(40, 10, 21, 0.8f);
		on(40, 15, 16, 0.3f);
		frames[21][40] = 0.2f;
		assertEquals((0.8f * 10 + 0.3f) / 11, TGBasicPitchNotes.amplitude(frames, new TGBasicPitchNotes.Event(10, 21, 61)), 1e-6);
	}
}
