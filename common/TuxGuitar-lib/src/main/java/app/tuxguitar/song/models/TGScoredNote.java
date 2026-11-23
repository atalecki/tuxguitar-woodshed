package app.tuxguitar.song.models;

/**
 * A note of a tab track as a take was scored against it (an expected note): where it is (its measure's number, its
 * beat's start in ticks from the measure's start, its string and fret, and whether it is a grace note), the key it
 * sounds, and how it was judged: on its length or not, and on its timing only (a dead note). Immutable.
 */
public final class TGScoredNote {

	private final int measure;
	private final long beat;
	private final int string;
	private final int fret;
	private final boolean grace;
	private final int key;
	private final boolean judgedOnLength;
	private final boolean timingOnly;

	public TGScoredNote(int measure, long beat, int string, int fret, boolean grace, int key, boolean judgedOnLength, boolean timingOnly) {
		this.measure = measure;
		this.beat = beat;
		this.string = string;
		this.fret = fret;
		this.grace = grace;
		this.key = key;
		this.judgedOnLength = judgedOnLength;
		this.timingOnly = timingOnly;
	}

	public int getMeasure() {
		return this.measure;
	}

	public long getBeat() {
		return this.beat;
	}

	public int getString() {
		return this.string;
	}

	public int getFret() {
		return this.fret;
	}

	public boolean isGrace() {
		return this.grace;
	}

	public int getKey() {
		return this.key;
	}

	public boolean isJudgedOnLength() {
		return this.judgedOnLength;
	}

	public boolean isTimingOnly() {
		return this.timingOnly;
	}
}
