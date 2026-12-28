package app.tuxguitar.song.models;

/**
 * What a note of the tab was judged in a take, one of four kinds, each its own class (made by its own factory), so a
 * verdict cannot be two of them and holds only what its kind has: played at its pitch (how far off its start was and
 * its timing credit, how long it was held and its length credit), a wrong pitch (what was played, and why it is wrong),
 * missed, or not scored (a ghost note left out). Only a note played at its pitch earns credits. Immutable.
 */
public abstract class TGNoteVerdict {

	public enum Kind {
		PLAYED, WRONG_PITCH, MISSED, NOT_SCORED
	}

	/** Why a pitch is wrong: another pitch played; a bend that did not reach its pitch; a trill without its other pitch. */
	public enum WrongPitch {
		PLAYED, BENT, TRILL_WITHOUT
	}

	private final TGScoredNote note;

	private TGNoteVerdict(TGScoredNote note) {
		this.note = note;
	}

	// played at its pitch: offset in milliseconds (late positive), held as a share of the written length
	public static Played played(TGScoredNote note, double offset, double timingCredit, double held, double lengthCredit) {
		return new Played(note, offset, timingCredit, held, lengthCredit);
	}

	// played at a wrong pitch: what was played (a bend: the furthest it reached; a trill: its pitch not played), and the
	// pitch expected there (a bend's furthest point), in cents (A4 = 6900)
	public static WrongPitched wrongPitch(TGScoredNote note, WrongPitch why, int playedCents, int expectedCents) {
		return new WrongPitched(note, why, playedCents, expectedCents);
	}

	public static TGNoteVerdict missed(TGScoredNote note) {
		return new Unplayed(note, Kind.MISSED);
	}

	public static TGNoteVerdict notScored(TGScoredNote note) {
		return new Unplayed(note, Kind.NOT_SCORED);
	}

	public TGScoredNote getNote() {
		return this.note;
	}

	public abstract Kind getKind();

	public boolean isRightPitch() {
		return false;
	}

	public double getTimingCredit() {
		return 0;
	}

	public double getLengthCredit() {
		return 0;
	}

	/** A note played at its pitch. */
	public static final class Played extends TGNoteVerdict {

		private final double offset;
		private final double timingCredit;
		private final double held;
		private final double lengthCredit;

		private Played(TGScoredNote note, double offset, double timingCredit, double held, double lengthCredit) {
			super(note);
			this.offset = offset;
			this.timingCredit = timingCredit;
			this.held = held;
			this.lengthCredit = lengthCredit;
		}

		public Kind getKind() {
			return Kind.PLAYED;
		}

		public boolean isRightPitch() {
			return true;
		}

		// how far off its start was, in milliseconds as heard: late positive, early negative
		public double getOffset() {
			return this.offset;
		}

		public double getTimingCredit() {
			return this.timingCredit;
		}

		// how long it was held, as a share of its written length
		public double getHeld() {
			return this.held;
		}

		public double getLengthCredit() {
			return this.lengthCredit;
		}
	}

	/** A note played at another pitch. */
	public static final class WrongPitched extends TGNoteVerdict {

		private final WrongPitch why;
		private final int playedCents;
		private final int expectedCents;

		private WrongPitched(TGScoredNote note, WrongPitch why, int playedCents, int expectedCents) {
			super(note);
			this.why = why;
			this.playedCents = playedCents;
			this.expectedCents = expectedCents;
		}

		public Kind getKind() {
			return Kind.WRONG_PITCH;
		}

		public WrongPitch getWhy() {
			return this.why;
		}

		public int getPlayedCents() {
			return this.playedCents;
		}

		public int getExpectedCents() {
			return this.expectedCents;
		}
	}

	/** A note not played: missed, or not scored. */
	private static final class Unplayed extends TGNoteVerdict {

		private final Kind kind;

		private Unplayed(TGScoredNote note, Kind kind) {
			super(note);
			this.kind = kind;
		}

		public Kind getKind() {
			return this.kind;
		}
	}
}
