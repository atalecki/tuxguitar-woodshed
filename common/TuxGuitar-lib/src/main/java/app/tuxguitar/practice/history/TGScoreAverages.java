package app.tuxguitar.practice.history;

import java.util.OptionalDouble;

/**
 * The average of each measure's last scores that count, as a practice history gives them (TGPracticeHistory.averages):
 * what interleaved practice weighs a measure by and Progress colours it by (TGPracticeBand).
 */
public interface TGScoreAverages {

	// no measure has a score
	TGScoreAverages NONE = (measure, count) -> OptionalDouble.empty();

	// the average of the measure's (from 1) last so many scores that count, of fewer when it has fewer; empty when it
	// has none
	OptionalDouble of(int measure, int count);
}
