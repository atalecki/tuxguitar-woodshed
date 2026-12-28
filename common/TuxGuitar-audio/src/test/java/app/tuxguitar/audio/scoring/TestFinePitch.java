package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

import org.junit.jupiter.api.Test;

/**
 * The fine pitch of contour notes, read with YIN from hand-made takes at 44100 Hz: tones (a sine, or a plucked-like
 * tone of eight decaying harmonics) whose pitch in cents is a function of the seconds, and contour notes over them whose
 * pitch every 11.6 ms is the tone's rounded to a third of a semitone.
 */
public class TestFinePitch {

	private static final int RATE = 44100;
	private static final double STEP = 256.0 / 22050;

	// a take of the seconds given, the tone sounding from one moment to another (silence around it)
	private static float[] take(double seconds, double from, double to, DoubleUnaryOperator cents, int harmonics) {
		float[] samples = new float[(int) (seconds * RATE)];
		double phase = 0;
		for (int index = (int) (from * RATE); index < (int) (to * RATE); index++) {
			double t = index / (double) RATE - from;
			samples[index] = (float) tone(phase, harmonics, t);
			phase += 2 * Math.PI * 440 * Math.pow(2, (cents.applyAsDouble(t) - 6900) / 1200) / RATE;
		}
		return samples;
	}

	// the harmonics' sum at the phase, each 1/h as loud, the higher ones dying faster
	private static double tone(double phase, int harmonics, double t) {
		double sum = 0;
		for (int h = 1; h <= harmonics; h++) {
			sum += Math.sin(h * phase) / h * Math.exp(-t * h);
		}
		return 0.4 * sum;
	}

	// the contour note over the tone, from one moment to another
	private static TGPlayedNote contour(double from, double to, DoubleUnaryOperator cents) {
		double[] steps = new double[(int) Math.round((to - from) / STEP)];
		for (int index = 0; index < steps.length; index++) {
			steps[index] = Math.round(cents.applyAsDouble(index * STEP) / (100 / 3.0)) * (100 / 3.0);
		}
		return new TGPlayedNote(from, to, steps, 0.5, true);
	}

	private static TGPlayedNote refined(float[] take, TGPlayedNote note, TGExpectedNote... expected) {
		return TGFinePitch.refine(take, RATE, Arrays.asList(expected), Arrays.asList(note)).get(0);
	}

	@Test
	public void aSineTwentyCentsFlatIsReadWithinACent() {
		DoubleUnaryOperator flat = t -> 6880;
		TGPlayedNote fine = refined(take(1, 0.2, 0.7, flat, 1), contour(0.2, 0.7, flat));
		assertFalse(fine.isContour());
		assertEquals(6880, fine.getPitch(), 1);
		assertEquals(0.5, fine.getLoudness());
		assertEquals(0.5, fine.getHeld(), 1e-9);
	}

	@Test
	public void aPluckedToneIsReadWithinTwoCentsFromLowEToHighFrets() {
		for (double cents : new double[] {4000 + 7, 4500 - 13, 5500 + 20, 6400 - 5, 7600 + 11, 8300 - 17}) {
			DoubleUnaryOperator steady = t -> cents;
			assertEquals(cents, refined(take(1, 0.1, 0.9, steady, 8), contour(0.1, 0.9, steady)).getPitch(), 2, String.valueOf(cents));
		}
	}

	@Test
	public void aBendIsFollowedMomentByMoment() {
		DoubleUnaryOperator bend = t -> 6600 + 200 * Math.min(1, t / 0.25);
		TGPlayedNote fine = refined(take(1, 0.1, 0.6, bend, 4), contour(0.1, 0.6, bend));
		assertEquals(6600, fine.getStartPitch(), 15);
		// the window across the bend's end reads a little over it
		assertEquals(6800, fine.getFurthest(true), 6);
		assertEquals(6800, fine.getCents()[30], 1);
		assertEquals(6700, fine.getCents()[11], 10);
	}

	@Test
	public void aNoteWhileTwoExpectedNotesSoundAtOnceKeepsTheContour() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.7, steady);
		TGPlayedNote kept = refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.2, 1, 69, 0.5), TestJudge.expected(0.2, 2, 64, 0.5));
		assertSame(note, kept);
		assertFalse(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.2, 1, 69, 0.25), TestJudge.expected(0.45, 1, 64, 0.25)).isContour());
		assertTrue(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.2, 1, 69, 0.3), TestJudge.expected(0.45, 2, 64, 0.25)).isContour());
	}

	@Test
	public void expectedNotesOneAfterTheOtherDoNotSoundAtOnceForAnyRounding() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.7, steady);
		assertFalse(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.2, 1, 69, 0.2500004), TestJudge.expected(0.45, 1, 64, 0.25)).isContour());
		assertTrue(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.2, 1, 69, 0.2515), TestJudge.expected(0.45, 2, 64, 0.25)).isContour());
	}

	@Test
	public void aChordStartingAfterTheNoteHasStoppedSoundingAloneDoesNotCount() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.7, steady);
		List<TGPlayedNote> played = Arrays.asList(note, contour(0.45, 0.7, t -> 6400), contour(0.45, 0.7, t -> 5900));
		List<TGExpectedNote> expected = Arrays.asList(TestJudge.expected(0.2, 1, 69, 0.25), TestJudge.expected(0.45, 1, 64, 0.25), TestJudge.expected(0.45, 2, 59, 0.25));
		assertFalse(TGFinePitch.refine(take(1, 0.2, 0.7, steady, 1), RATE, expected, played).get(0).isContour());
	}

	@Test
	public void expectedNotesSoundingAtOnceOutsideTheNoteDoNotCount() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.7, steady);
		assertFalse(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.7, 1, 69, 0.5), TestJudge.expected(0.7, 2, 64, 0.5)).isContour());
		assertFalse(refined(take(1, 0.2, 0.7, steady, 1), note, TestJudge.expected(0.0, 1, 69, 0.2), TestJudge.expected(0.0, 2, 64, 0.2)).isContour());
	}

	@Test
	public void noiseDoesNotLockAndKeepsTheContour() {
		float[] noise = new float[RATE];
		Random random = new Random(7);
		for (int index = 0; index < noise.length; index++) {
			noise[index] = (float) (random.nextGaussian() * 0.2);
		}
		TGPlayedNote note = contour(0.2, 0.7, t -> 6900);
		assertSame(note, refined(noise, note));
	}

	@Test
	public void momentsThatDoNotLockTakeTheNearestThatDid() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.9, steady);
		TGPlayedNote fine = refined(take(1, 0.2, 0.6, steady, 1), note);
		assertFalse(fine.isContour());
		// the windows across the tone's end read a few cents off
		assertEquals(6880, fine.getFurthest(false), 5);
		assertEquals(6880, fine.getFurthest(true), 5);
		assertEquals(6880, fine.getPitch(), 1);
	}

	@Test
	public void aNoteMostlyInSilenceKeepsTheContour() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote note = contour(0.2, 0.9, steady);
		assertTrue(refined(take(1, 0.2, 0.4, steady, 1), note).isContour());
	}

	@Test
	public void aNoteAtTheVeryStartOrEndOfTheTakeIsRead() {
		DoubleUnaryOperator steady = t -> 6880;
		assertEquals(6880, refined(take(0.5, 0, 0.5, steady, 1), contour(0, 0.5, steady)).getPitch(), 1);
	}

	@Test
	public void aNoteIsReadOnlyUntilAnotherPlayedNoteStarts() {
		DoubleUnaryOperator twoNotes = t -> (t < 0.125 ? 6900 : 7100);
		float[] run = take(1, 0.2, 0.45, twoNotes, 4);
		TGPlayedNote first = contour(0.2, 0.45, t -> 6900);
		TGPlayedNote second = contour(0.325, 0.45, t -> 7100);
		List<TGPlayedNote> refined = TGFinePitch.refine(run, RATE, Arrays.asList(), Arrays.asList(first, second));
		assertFalse(refined.get(0).isContour());
		assertEquals(6900, refined.get(0).getFurthest(true), 2);
	}

	@Test
	public void aNoteAnotherStartsRightAfterKeepsTheContour() {
		DoubleUnaryOperator steady = t -> 6880;
		TGPlayedNote first = contour(0.2, 0.45, steady);
		List<TGPlayedNote> refined = TGFinePitch.refine(take(1, 0.2, 0.45, steady, 1), RATE, Arrays.asList(), Arrays.asList(first, contour(0.21, 0.45, steady)));
		assertSame(first, refined.get(0));
		assertFalse(refined.get(1).isContour());
	}

	@Test
	public void aFineNoteIsLeftAsItIs() {
		TGPlayedNote given = new TGPlayedNote(0.2, 0.7, new double[] {6900});
		List<TGPlayedNote> refined = TGFinePitch.refine(take(1, 0.2, 0.7, t -> 6880, 1), RATE, Arrays.asList(), Arrays.asList(given));
		assertSame(given, refined.get(0));
	}

	@Test
	public void yinsLowestDipIsReadBetweenLagsByAParabola() {
		assertEquals(10.0, TGFinePitch.between(10, 0.5, 0.1, 0.5), 1e-12);
		assertEquals(10.125, TGFinePitch.between(10, 0.6, 0.1, 0.4), 1e-12);
	}
}
