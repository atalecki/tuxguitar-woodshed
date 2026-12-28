package app.tuxguitar.song.models;

/**
 * A note played in a take that the tab does not have: where it starts (the measure's number, the start of the nearest
 * beat before it in ticks from the measure's start, and how many milliseconds after that beat) and its pitch in cents
 * (A4 = 6900). Immutable.
 */
public final class TGExtraNote {

	private final int measure;
	private final long beat;
	private final double offset;
	private final int cents;

	public TGExtraNote(int measure, long beat, double offset, int cents) {
		this.measure = measure;
		this.beat = beat;
		this.offset = offset;
		this.cents = cents;
	}

	public int getMeasure() {
		return this.measure;
	}

	public long getBeat() {
		return this.beat;
	}

	public double getOffset() {
		return this.offset;
	}

	public int getCents() {
		return this.cents;
	}
}
