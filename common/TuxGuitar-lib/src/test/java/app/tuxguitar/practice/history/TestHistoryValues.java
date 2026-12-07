package app.tuxguitar.practice.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * The entries of a practice history: a scored measure (one measure's score from one scored take) and a practised
 * measure (time spent on a measure on a day at a tempo). Each reads back what it was made of, and cannot be made of a
 * value no entry has.
 */
public class TestHistoryValues {

	private static final LocalDate DAY = LocalDate.of(2026, 3, 1);

	private static TGScoredMeasure scored(int measure, long when, int tabTrack) {
		return TGScoredMeasure.of(measure, when, 58, 80, tabTrack, "0a1b", "Normal");
	}

	@Test
	public void aScoredMeasureReadsBackWhatItWasMadeOf() {
		TGScoredMeasure scored = TGScoredMeasure.of(2, 1000L, 58, 80, 3, "0a1b", "Normal");

		assertEquals("2 1000 58 80 3 0a1b Normal", scored.getMeasure() + " " + scored.getWhen() + " " + scored.getScore() + " " + scored.getTempoPercent() + " "
			+ scored.getTabTrack() + " " + scored.getTabDigest() + " " + scored.getPreset());
		assertEquals("m2 58 at 80%, track 3, Normal, tab 0a1b, when 1000", scored.toString());
	}

	// the bounds belong to the inside: a score of 0 and of 100, measure 1, tab track 1, a tempo of 1%
	@Test
	public void aScoredMeasureTakesItsBounds() {
		assertEquals("m1 0 at 1%, track 1, Strict, tab , when 0", TGScoredMeasure.of(1, 0L, 0, 1, 1, "", "Strict").toString());
		assertEquals(100, TGScoredMeasure.of(1, 0L, 100, 1, 1, "", "Strict").getScore());
	}

	// measure, score, tempo percent, tab track: one of them just outside what a score has
	@Test
	public void aScoredMeasureCannotHoldAValueNoScoreHas() {
		int[][] outside = {{0, 50, 80, 1}, {1, -1, 80, 1}, {1, 101, 80, 1}, {1, 50, 0, 1}, {1, 50, 80, 0}};
		for (int[] parts : outside) {
			assertThrows(IllegalArgumentException.class, () -> TGScoredMeasure.of(parts[0], 0L, parts[1], parts[2], parts[3], "0a1b", "Normal"), Arrays.toString(parts));
		}
	}

	// the log keeps an entry on one line, its parts apart by tabs
	@Test
	public void aScoredMeasureCannotHoldTextThatBreaksALine() {
		String[][] breaking = {{"a\tb", "Normal"}, {"a\nb", "Normal"}, {"a\rb", "Normal"}, {"0a1b", "No\trmal"}, {"0a1b", "Nor\nmal"}, {"0a1b", "Nor\rmal"},
			{"\tab", "Normal"}, {"\nab", "Normal"}, {"\rab", "Normal"}};
		for (String[] texts : breaking) {
			assertThrows(IllegalArgumentException.class, () -> TGScoredMeasure.of(1, 0L, 50, 80, 1, texts[0], texts[1]), Arrays.toString(texts));
		}
	}

	@Test
	public void aScoredMeasureNeedsItsTexts() {
		Executable noDigest = () -> TGScoredMeasure.of(1, 0L, 50, 80, 1, null, "Normal");
		Executable noPreset = () -> TGScoredMeasure.of(1, 0L, 50, 80, 1, "0a1b", null);

		assertThrows(IllegalArgumentException.class, noDigest);
		assertThrows(IllegalArgumentException.class, noPreset);
	}

	// one scored measure, kept twice, is known again by when it was scored, its measure and its tab track
	@Test
	public void aScoredMeasureIsKnownByWhenItsMeasureAndItsTabTrack() {
		TGScoredMeasure other = TGScoredMeasure.of(2, 1000L, 12, 55, 3, "ffff", "Strict");

		assertTrue(scored(2, 1000L, 3).isSame(other));
		assertFalse(scored(2, 1001L, 3).isSame(other));
		assertFalse(scored(1, 1000L, 3).isSame(other));
		assertFalse(scored(2, 1000L, 4).isSame(other));
	}

	@Test
	public void scoredMeasuresAreEqualWhenEveryPartIs() {
		assertEquals(scored(2, 1000L, 3), scored(2, 1000L, 3));
		assertEquals(scored(2, 1000L, 3).hashCode(), scored(2, 1000L, 3).hashCode());
		assertNotEquals(scored(2, 1000L, 3), TGScoredMeasure.of(2, 1000L, 12, 55, 3, "ffff", "Strict"));
		assertNotEquals(scored(2, 1000L, 3), "m2");
	}

	// one part apart is another scored measure, whichever part it is
	@Test
	public void scoredMeasuresOnePartApartAreNotEqual() {
		TGScoredMeasure scored = TGScoredMeasure.of(2, 1000L, 58, 80, 3, "0a1b", "Normal");

		assertNotEquals(scored, TGScoredMeasure.of(1, 1000L, 58, 80, 3, "0a1b", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1001L, 58, 80, 3, "0a1b", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1000L, 59, 80, 3, "0a1b", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1000L, 58, 81, 3, "0a1b", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1000L, 58, 80, 4, "0a1b", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1000L, 58, 80, 3, "0a1c", "Normal"));
		assertNotEquals(scored, TGScoredMeasure.of(2, 1000L, 58, 80, 3, "0a1b", "Strict"));
	}

	@Test
	public void aPractisedMeasureReadsBackWhatItWasMadeOf() {
		TGPractisedMeasure practised = TGPractisedMeasure.of(2, DAY, 80, 2500L);

		assertEquals("2 2026-03-01 80 2500", practised.getMeasure() + " " + practised.getDate() + " " + practised.getTempoPercent() + " " + practised.getMillis());
		assertEquals("m2 2500 ms at 80% on 2026-03-01", practised.toString());
	}

	@Test
	public void aPractisedMeasureTakesItsBounds() {
		assertEquals("m1 1 ms at 1% on 2026-03-01", TGPractisedMeasure.of(1, DAY, 1, 1L).toString());
	}

	// measure, tempo percent, milliseconds: one of them just outside what practice has
	@Test
	public void aPractisedMeasureCannotHoldAValueNoPracticeHas() {
		int[][] outside = {{0, 80, 2500}, {1, 0, 2500}, {1, 80, 0}};
		for (int[] parts : outside) {
			assertThrows(IllegalArgumentException.class, () -> TGPractisedMeasure.of(parts[0], DAY, parts[1], parts[2]), Arrays.toString(parts));
		}
	}

	@Test
	public void aPractisedMeasureNeedsItsDay() {
		assertThrows(IllegalArgumentException.class, () -> TGPractisedMeasure.of(1, null, 80, 2500L));
	}

	@Test
	public void practisedMeasuresAreEqualWhenEveryPartIs() {
		assertEquals(TGPractisedMeasure.of(2, DAY, 80, 2500L), TGPractisedMeasure.of(2, DAY, 80, 2500L));
		assertEquals(TGPractisedMeasure.of(2, DAY, 80, 2500L).hashCode(), TGPractisedMeasure.of(2, DAY, 80, 2500L).hashCode());
		assertNotEquals(TGPractisedMeasure.of(2, DAY, 80, 2500L), TGPractisedMeasure.of(2, DAY, 80, 2501L));
		assertNotEquals(TGPractisedMeasure.of(2, DAY, 80, 2500L), "m2");
	}

	@Test
	public void practisedMeasuresOnePartApartAreNotEqual() {
		TGPractisedMeasure practised = TGPractisedMeasure.of(2, DAY, 80, 2500L);

		assertNotEquals(practised, TGPractisedMeasure.of(3, DAY, 80, 2500L));
		assertNotEquals(practised, TGPractisedMeasure.of(2, DAY.plusDays(1), 80, 2500L));
		assertNotEquals(practised, TGPractisedMeasure.of(2, DAY, 81, 2500L));
	}
}
