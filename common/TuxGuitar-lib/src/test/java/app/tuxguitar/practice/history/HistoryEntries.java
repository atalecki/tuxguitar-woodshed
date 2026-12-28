package app.tuxguitar.practice.history;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Entries of a practice history for its tests: scored on tab track 1 with Normal at 100%, the tab "tab" then. */
final class HistoryEntries {

	static final ZoneId UTC = ZoneOffset.UTC;
	static final String TAB = "tab";
	// the tab of every measure of every track is still what the entries were scored against
	static final TGTabDigests UNCHANGED = (tabTrack, measure) -> TAB;

	private HistoryEntries() {
	}

	// the text so many times over
	static String times(String text, int count) {
		return String.join("", Collections.nCopies(count, text));
	}

	static TGScoredMeasure scored(int measure, long when, int score) {
		return TGScoredMeasure.of(measure, when, score, 100, 1, TAB, "Normal");
	}

	// noon of the day in UTC, in epoch milliseconds
	static long noon(String day) {
		return LocalDate.parse(day).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
	}

	static TGPractisedMeasure practised(int measure, String day, int tempoPercent, long millis) {
		return TGPractisedMeasure.of(measure, LocalDate.parse(day), tempoPercent, millis);
	}

	static TGPracticeHistory scores(TGScoredMeasure... scored) {
		return TGPracticeHistory.of(List.of(scored), Collections.emptyList());
	}

	static TGPracticeHistory practice(TGPractisedMeasure... practised) {
		return TGPracticeHistory.of(Collections.emptyList(), List.of(practised));
	}

	// the measure scored at each of the scores, the oldest first, a millisecond apart from the time given
	static List<TGScoredMeasure> oldestFirst(int measure, long from, int... scores) {
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
		for (int i = 0; i < scores.length; i++) {
			scored.add(scored(measure, from + i, scores[i]));
		}
		return scored;
	}
}
