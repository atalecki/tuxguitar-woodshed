package app.tuxguitar.practice.progress;

import java.util.Collections;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import app.tuxguitar.practice.history.TGPracticeDay;

/**
 * The trend of what is selected in Progress: one day per day that has a scored or a practised measure of it, in order
 * (TGPracticeHistory.days), and what sums them up: the time practised in all, the best tempo (the top tempo of any
 * day) and the latest score (the score of the last day that has one). Immutable.
 */
public final class TGProgressTrend {

	private final List<TGPracticeDay> days;

	TGProgressTrend(List<TGPracticeDay> days) {
		this.days = Collections.unmodifiableList(days);
	}

	public List<TGPracticeDay> getDays() {
		return this.days;
	}

	// nothing yet: no day
	public boolean isEmpty() {
		return this.days.isEmpty();
	}

	// the time practised on all the days, in milliseconds
	public long getMillis() {
		return this.days.stream().mapToLong(TGPracticeDay::getMillis).sum();
	}

	// the top tempo practised at on any day, in percent of the written tempo; none when nothing was practised
	public OptionalInt getBestTempo() {
		return this.days.stream().map(TGPracticeDay::getTempoPercent).filter(OptionalInt::isPresent).mapToInt(OptionalInt::getAsInt).max();
	}

	// the score of the last day that has one; none when nothing was scored
	public OptionalDouble getLatestScore() {
		return this.days.stream().map(TGPracticeDay::getScore).filter(OptionalDouble::isPresent).reduce((earlier, later) -> later).orElse(OptionalDouble.empty());
	}
}
