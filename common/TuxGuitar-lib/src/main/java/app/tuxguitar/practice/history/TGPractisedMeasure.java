package app.tuxguitar.practice.history;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Time spent on a measure, an entry of a song's practice history: the measure (from 1), the day, the tempo it sounded
 * at in percent of its written tempo, and for how long, in milliseconds (above 0). Immutable.
 */
public final class TGPractisedMeasure {

	private final int measure;
	private final LocalDate date;
	private final int tempoPercent;
	private final long millis;

	private TGPractisedMeasure(int measure, LocalDate date, int tempoPercent, long millis) {
		this.measure = measure;
		this.date = date;
		this.tempoPercent = tempoPercent;
		this.millis = millis;
	}

	// the practised measure of those parts; refuses a part no practice has (IllegalArgumentException)
	public static TGPractisedMeasure of(int measure, LocalDate date, int tempoPercent, long millis) {
		TGHistoryChecks.atLeastOne("measure", measure);
		TGHistoryChecks.atLeastOne("tempo percent", tempoPercent);
		TGHistoryChecks.atLeastOne("milliseconds", millis);
		if (date == null) {
			throw new IllegalArgumentException("A practised measure has a day.");
		}
		return new TGPractisedMeasure(measure, date, tempoPercent, millis);
	}

	public int getMeasure() {
		return this.measure;
	}

	public LocalDate getDate() {
		return this.date;
	}

	// the tempo it sounded at, in percent of the measure's written tempo
	public int getTempoPercent() {
		return this.tempoPercent;
	}

	public long getMillis() {
		return this.millis;
	}

	public boolean equals(Object other) {
		if (!(other instanceof TGPractisedMeasure)) {
			return false;
		}
		TGPractisedMeasure practised = (TGPractisedMeasure) other;
		return (this.measure == practised.measure && this.date.equals(practised.date) && this.tempoPercent == practised.tempoPercent && this.millis == practised.millis);
	}

	public int hashCode() {
		return Objects.hash(this.measure, this.date, this.tempoPercent, this.millis);
	}

	// "m2 2500 ms at 80% on 2026-03-01": a reading for tests and logs
	public String toString() {
		return "m" + this.measure + " " + this.millis + " ms at " + this.tempoPercent + "% on " + this.date;
	}
}
