package app.tuxguitar.audio;

import app.tuxguitar.song.models.TGTake;

/**
 * A take and the stretch of the song its clips cover, from the start of the first to the end of the last, in ticks
 * from the song start, and the measures holding them, from the first to the last (by number). Measures inserted inside
 * a take are spanned over.
 */
public final class TGTakeSpan {

	private final TGTake take;
	private final long start;
	private final long end;
	private final int firstMeasure;
	private final int lastMeasure;

	public TGTakeSpan(TGTake take, long start, long end, int firstMeasure, int lastMeasure) {
		this.take = take;
		this.start = start;
		this.end = end;
		this.firstMeasure = firstMeasure;
		this.lastMeasure = lastMeasure;
	}

	public TGTake getTake() {
		return this.take;
	}

	public long getStart() {
		return this.start;
	}

	public long getEnd() {
		return this.end;
	}

	public int getFirstMeasure() {
		return this.firstMeasure;
	}

	public int getLastMeasure() {
		return this.lastMeasure;
	}
}
