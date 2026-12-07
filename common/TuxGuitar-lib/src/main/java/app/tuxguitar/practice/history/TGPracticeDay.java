package app.tuxguitar.practice.history;

import java.time.LocalDate;
import java.util.OptionalDouble;

/**
 * One day of the trend of a range of measures (TGPracticeHistory.days): the average of the scores of that day (none: no
 * measure of the range was scored), the tempo practised at, in percent of the written tempo, each tempo counted by the
 * time practised at it (none: nothing was practised), and the time practised, in milliseconds. Immutable.
 */
public final class TGPracticeDay {

	private final LocalDate date;
	private final OptionalDouble score;
	private final OptionalDouble tempoPercent;
	private final long millis;

	TGPracticeDay(LocalDate date, OptionalDouble score, OptionalDouble tempoPercent, long millis) {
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

	public OptionalDouble getTempoPercent() {
		return this.tempoPercent;
	}

	public long getMillis() {
		return this.millis;
	}

	private static String read(OptionalDouble value) {
		return (value.isPresent() ? String.valueOf(value.getAsDouble()) : "-");
	}

	// "2026-03-01: score 60.0, tempo -, 0 ms": a reading for tests and logs
	public String toString() {
		return this.date + ": score " + read(this.score) + ", tempo " + read(this.tempoPercent) + ", " + this.millis + " ms";
	}
}
