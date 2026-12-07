package app.tuxguitar.practice.history;

import java.time.LocalDate;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * One day of the trend of a range of measures (TGPracticeHistory.days): the average of the scores of that day (none: no
 * measure of the range was scored), the top tempo practised at that day, in percent of the written tempo, however
 * briefly (none: nothing was practised), and the time practised, in milliseconds. Immutable.
 */
public final class TGPracticeDay {

	private final LocalDate date;
	private final OptionalDouble score;
	private final OptionalInt tempoPercent;
	private final long millis;

	TGPracticeDay(LocalDate date, OptionalDouble score, OptionalInt tempoPercent, long millis) {
		this.date = date;
		this.score = score;
		this.tempoPercent = tempoPercent;
		this.millis = millis;
	}

	public LocalDate getDate() {
		return this.date;
	}

	public OptionalDouble getScore() {
		return this.score;
	}

	public OptionalInt getTempoPercent() {
		return this.tempoPercent;
	}

	public long getMillis() {
		return this.millis;
	}

	// "2026-03-01: score 60.0, tempo 80, 0 ms" ("-" for none): a reading for tests and logs
	public String toString() {
		return this.date + ": score " + (this.score.isPresent() ? String.valueOf(this.score.getAsDouble()) : "-") + ", tempo "
			+ (this.tempoPercent.isPresent() ? String.valueOf(this.tempoPercent.getAsInt()) : "-") + ", " + this.millis + " ms";
	}
}
