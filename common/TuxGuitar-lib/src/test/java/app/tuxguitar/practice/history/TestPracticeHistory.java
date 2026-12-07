package app.tuxguitar.practice.history;

import static app.tuxguitar.practice.history.HistoryEntries.UNCHANGED;
import static app.tuxguitar.practice.history.HistoryEntries.UTC;
import static app.tuxguitar.practice.history.HistoryEntries.noon;
import static app.tuxguitar.practice.history.HistoryEntries.oldestFirst;
import static app.tuxguitar.practice.history.HistoryEntries.practice;
import static app.tuxguitar.practice.history.HistoryEntries.practised;
import static app.tuxguitar.practice.history.HistoryEntries.scored;
import static app.tuxguitar.practice.history.HistoryEntries.scores;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * A song's practice history: its scored measures (one kept twice counts once) and its practised measures (added up per
 * measure, day and tempo), and what is read of it: a measure's scores, the newest first; the average of its last so
 * many scores that count (the tab still what it was); and the trend by day of a range of measures.
 */
public class TestPracticeHistory {

	private static String read(List<?> entries) {
		return entries.stream().map(Object::toString).collect(Collectors.joining(" | "));
	}

	// "58, 55": the scores, in the order given
	private static String scoresOf(List<TGScoredMeasure> scored) {
		return scored.stream().map(entry -> String.valueOf(entry.getScore())).collect(Collectors.joining(", "));
	}

	private static TGPracticeHistory history(List<TGScoredMeasure> scored) {
		return TGPracticeHistory.of(scored, Collections.emptyList());
	}

	@Test
	public void theEmptyHistoryHoldsNothing() {
		assertEquals("[] [] [] []", TGPracticeHistory.EMPTY.getScored() + " " + TGPracticeHistory.EMPTY.getPractised() + " " + TGPracticeHistory.EMPTY.scores(1) + " "
			+ TGPracticeHistory.EMPTY.days(1, 8, UTC));
	}

	@Test
	public void aHistoryWithAnEntryOfEitherKindIsNotEmpty() {
		assertEquals("true false false", TGPracticeHistory.EMPTY.isEmpty() + " " + scores(scored(2, 1000L, 58)).isEmpty() + " "
			+ practice(practised(2, "2026-03-01", 80, 500L)).isEmpty());
	}

	@Test
	public void aScoredMeasureKeptTwiceCountsOnce() {
		TGScoredMeasure again = TGScoredMeasure.of(2, 1000L, 99, 50, 1, "other", "Strict");

		TGPracticeHistory history = scores(scored(2, 1000L, 58), scored(3, 1000L, 70), again, scored(2, 1001L, 60));

		assertEquals("58 70 60", history.getScored().stream().map(entry -> String.valueOf(entry.getScore())).collect(Collectors.joining(" ")));
	}

	@Test
	public void aMeasuresScoresReadNewestFirst() {
		TGPracticeHistory history = scores(scored(2, 2000L, 55), scored(3, 2500L, 99), scored(2, 3000L, 58), scored(2, 1000L, 50));

		assertEquals("58, 55, 50 / 99 / ", scoresOf(history.scores(2)) + " / " + scoresOf(history.scores(3)) + " / " + scoresOf(history.scores(4)));
	}

	// scored at the same moment against two tab tracks: in the order kept
	@Test
	public void scoresOfTheSameMomentStayInTheOrderKept() {
		TGScoredMeasure onTrack2 = TGScoredMeasure.of(2, 1000L, 70, 100, 2, "tab", "Normal");

		assertEquals("58, 70", scoresOf(scores(scored(2, 1000L, 58), onTrack2).scores(2)));
	}

	@Test
	public void theHistoryKeepsItsOwnEntries() {
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>(List.of(scored(2, 1000L, 58)));
		List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>(List.of(practised(2, "2026-03-01", 80, 500L)));
		TGPracticeHistory history = TGPracticeHistory.of(scored, practised);

		scored.clear();
		practised.clear();

		assertEquals("1 1", history.getScored().size() + " " + history.getPractised().size());
		assertThrows(UnsupportedOperationException.class, () -> history.getScored().clear());
		assertThrows(UnsupportedOperationException.class, () -> history.getPractised().clear());
		assertThrows(UnsupportedOperationException.class, () -> history.scores(2).clear());
	}

	// practice is added up per measure, day and tempo, and read by day, then measure, then tempo
	@Test
	public void practiceIsAddedUpPerMeasureDayAndTempo() {
		TGPracticeHistory history = practice(practised(2, "2026-03-02", 80, 500L), practised(2, "2026-03-01", 100, 2000L), practised(1, "2026-03-02", 80, 300L),
			practised(2, "2026-03-02", 80, 700L), practised(2, "2026-03-02", 60, 100L), practised(2, "2026-03-01", 100, 1L));

		assertEquals("m2 2001 ms at 100% on 2026-03-01 | m1 300 ms at 80% on 2026-03-02 | m2 100 ms at 60% on 2026-03-02 | m2 1200 ms at 80% on 2026-03-02",
			read(history.getPractised()));
	}

	// two histories as one: what a log holds and what is added to it
	@Test
	public void twoHistoriesJoinAsOne() {
		TGPracticeHistory first = TGPracticeHistory.of(List.of(scored(2, 1000L, 58)), List.of(practised(2, "2026-03-01", 80, 500L)));
		TGPracticeHistory second = TGPracticeHistory.of(List.of(scored(2, 1000L, 58), scored(2, 2000L, 60)), List.of(practised(2, "2026-03-01", 80, 500L)));

		TGPracticeHistory joined = first.with(second);

		assertEquals("60, 58 / m2 1000 ms at 80% on 2026-03-01", scoresOf(joined.scores(2)) + " / " + read(joined.getPractised()));
	}

	// the average of the last so many scores, the scores given oldest first
	private static String average(int count, int... scores) {
		return String.valueOf(history(oldestFirst(2, 1000L, scores)).averages(UNCHANGED).of(2, count));
	}

	@Test
	public void theAverageIsOfTheLastSoManyScores() {
		assertEquals("OptionalDouble[100.0] OptionalDouble[90.0] OptionalDouble[80.0] OptionalDouble[60.0] OptionalDouble[60.0]",
			average(1, 20, 40, 60, 80, 100) + " " + average(2, 20, 40, 60, 80, 100) + " " + average(3, 20, 40, 60, 80, 100) + " " + average(5, 20, 40, 60, 80, 100)
				+ " " + average(9, 20, 40, 60, 80, 100));
	}

	@Test
	public void theAverageIsNotRounded() {
		assertEquals(89.0 + 2.0 / 3.0, history(oldestFirst(2, 1000L, 89, 90, 90)).averages(UNCHANGED).of(2, 3).getAsDouble(), 1e-9);
	}

	@Test
	public void aMeasureWithoutScoresHasNoAverage() {
		TGScoreAverages averages = history(oldestFirst(2, 1000L, 50)).averages(UNCHANGED);

		assertEquals("OptionalDouble.empty OptionalDouble[50.0]", averages.of(3, 3) + " " + averages.of(2, 3));
		assertEquals("OptionalDouble.empty", String.valueOf(TGScoreAverages.NONE.of(2, 3)));
	}

	// a score counts only while the tab of its measure on its tab track is what it was: the last so many of those that
	// count are averaged
	@Test
	public void aScoreWhoseTabHasChangedDoesNotCount() {
		TGScoredMeasure old = TGScoredMeasure.of(2, 1000L, 30, 100, 1, "old", "Normal");
		TGScoredMeasure onTrack2 = TGScoredMeasure.of(2, 2000L, 40, 100, 2, "two", "Normal");
		TGScoredMeasure gone = TGScoredMeasure.of(2, 5000L, 10, 100, 3, "three", "Normal");
		TGPracticeHistory history = scores(old, onTrack2, scored(2, 3000L, 80), scored(2, 4000L, 90), gone);
		TGTabDigests now = (tabTrack, measure) -> (tabTrack == 3 ? null : tabTrack == 2 ? "two" : measure == 2 ? "tab" : "elsewhere");

		assertEquals("OptionalDouble[70.0] OptionalDouble[90.0]", history.averages(now).of(2, 3) + " " + history.averages(now).of(2, 1));
		assertEquals("OptionalDouble.empty", String.valueOf(history.averages((tabTrack, measure) -> "new").of(2, 3)));
	}

	private static String trend(TGPracticeHistory history, int from, int to, ZoneId zone) {
		return read(history.days(from, to, zone));
	}

	// a day's score is the average of its scored measures of the range, whether their tab has changed or not
	@Test
	public void aDaysScoreIsTheAverageOfItsScoredMeasures() {
		TGPracticeHistory history = scores(scored(2, noon("2026-03-03"), 90), scored(2, noon("2026-03-01"), 40), scored(2, noon("2026-03-01") + 1, 61),
			scored(3, noon("2026-03-01"), 80));

		assertEquals("2026-03-01: score 60.333333333333336, tempo -, 0 ms | 2026-03-03: score 90.0, tempo -, 0 ms", trend(history, 1, 8, UTC));
	}

	// a day's time is what was practised that day, its tempo each tempo by the time practised at it
	@Test
	public void aDaysTempoCountsEachTempoByItsTime() {
		TGPracticeHistory history = practice(practised(2, "2026-03-02", 80, 60000L), practised(2, "2026-03-01", 60, 90000L), practised(3, "2026-03-01", 100, 30000L));

		assertEquals("2026-03-01: score -, tempo 70.0, 120000 ms | 2026-03-02: score -, tempo 80.0, 60000 ms", trend(history, 1, 8, UTC));
	}

	@Test
	public void theTrendCountsTheMeasuresOfItsRangeOnly() {
		TGPracticeHistory history = TGPracticeHistory.of(List.of(scored(2, noon("2026-03-01"), 40), scored(5, noon("2026-03-01"), 80)),
			List.of(practised(2, "2026-03-01", 60, 60000L), practised(5, "2026-03-01", 100, 60000L), practised(5, "2026-03-02", 100, 30000L)));

		assertEquals("2026-03-01: score 60.0, tempo 80.0, 120000 ms | 2026-03-02: score -, tempo 100.0, 30000 ms", trend(history, 1, 8, UTC));
		assertEquals("2026-03-01: score 80.0, tempo 100.0, 60000 ms | 2026-03-02: score -, tempo 100.0, 30000 ms", trend(history, 5, 8, UTC));
		assertEquals("2026-03-01: score 40.0, tempo 60.0, 60000 ms", trend(history, 2, 2, UTC));
		assertEquals("2026-03-01: score 40.0, tempo 60.0, 60000 ms", trend(history, 1, 4, UTC));
		assertEquals("", trend(history, 3, 4, UTC));
	}

	// a scored measure's day is the day it was scored where the musician is
	@Test
	public void aScoredMeasuresDayIsTheDayOfItsZone() {
		TGPracticeHistory history = scores(scored(2, noon("2026-03-01"), 40));

		assertEquals("2026-03-02: score 40.0, tempo -, 0 ms", trend(history, 1, 8, ZoneId.of("Pacific/Auckland")));
		assertEquals("2026-03-01: score 40.0, tempo -, 0 ms", trend(history, 1, 8, ZoneId.of("America/New_York")));
	}

	@Test
	public void aDayReadsBackWhatItHolds() {
		TGPracticeDay day = TGPracticeHistory.of(List.of(scored(2, noon("2026-03-01"), 40)), List.of(practised(2, "2026-03-01", 60, 60000L))).days(1, 8, UTC).get(0);

		assertEquals("2026-03-01 OptionalDouble[40.0] OptionalDouble[60.0] 60000", day.getDate() + " " + day.getScore() + " " + day.getTempoPercent() + " " + day.getMillis());
	}
}
