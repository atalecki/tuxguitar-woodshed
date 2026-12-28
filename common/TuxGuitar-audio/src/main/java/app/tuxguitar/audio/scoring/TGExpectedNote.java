package app.tuxguitar.audio.scoring;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import app.tuxguitar.song.models.TGScoredNote;

/**
 * A note of the tab track where a take is, as the take should hold it: the scored note (where it is in the tab, its
 * key), its start in seconds from the take's first sample, its written length in seconds as heard, and the rules its
 * effects bring (the README's table of tab effects): a bend's furthest point in cents above its key and where the bend
 * is held there, a trill's other key. Immutable.
 */
public final class TGExpectedNote {

	/** The judging rules a note's effects bring. */
	public enum Rule {
		// timing only, at any pitch
		DEAD,
		// not scored when missed
		GHOST,
		// its own note, twice the timing windows
		GRACE,
		NEVER_SHORT,
		// its pitch is the played note's median, with more tolerance
		VIBRATO,
		// notes played while it glides are not extra
		SLIDE,
		// right when both its pitches are played during it
		TRILL,
		// repeated notes of its pitch during it are not extra
		TREMOLO_PICKING,
		// right only when the played pitch reaches its furthest point
		BEND
	}

	// the rules of the notes not judged on length
	private static final Set<Rule> NOT_ON_LENGTH = EnumSet.of(Rule.DEAD, Rule.GRACE, Rule.TRILL, Rule.TREMOLO_PICKING);

	private final TGScoredNote note;
	private final double start;
	private final double length;
	private final Set<Rule> rules;
	private final Bend bend;
	private final int trillKey;

	/**
	 * A bend's (or tremolo bar's) furthest point, in cents from the key, and where it is written there: from and to, as
	 * shares (0 to 1) of the note, the first point at that value to the last of the points after it at that value too.
	 * Immutable.
	 */
	public static final class Bend {

		public static final Bend NONE = new Bend(0, 0, 0);

		private final int cents;
		private final double from;
		private final double to;

		public Bend(int cents, double from, double to) {
			this.cents = cents;
			this.from = from;
			this.to = to;
		}

		public int getCents() {
			return this.cents;
		}

		public double getFrom() {
			return this.from;
		}

		public double getTo() {
			return this.to;
		}
	}

	// bend: its furthest point (BEND; else Bend.NONE); trillKey: the trill's other key (TRILL)
	public TGExpectedNote(TGScoredNote note, double start, double length, Set<Rule> rules, Bend bend, int trillKey) {
		this.note = note;
		this.start = start;
		this.length = length;
		this.rules = Collections.unmodifiableSet(rules.isEmpty() ? EnumSet.noneOf(Rule.class) : EnumSet.copyOf(rules));
		this.bend = bend;
		this.trillKey = trillKey;
	}

	// the scored note of a note with these rules: a grace note's, judged on its length or not, on timing only or not
	public static TGScoredNote scored(int measure, long beat, int string, int fret, int key, Set<Rule> rules) {
		return new TGScoredNote(measure, beat, string, fret, rules.contains(Rule.GRACE), key, Collections.disjoint(rules, NOT_ON_LENGTH), rules.contains(Rule.DEAD));
	}

	public TGScoredNote getNote() {
		return this.note;
	}

	public double getStart() {
		return this.start;
	}

	public double getLength() {
		return this.length;
	}

	public boolean has(Rule rule) {
		return this.rules.contains(rule);
	}

	// its pitch in cents
	public int getCents() {
		return this.note.getKey() * 100;
	}

	// the bend's furthest point, in cents from the key
	public int getBend() {
		return this.bend.getCents();
	}

	// where the bend is written at its furthest point, as shares of the note
	public Bend getBendHold() {
		return this.bend;
	}

	public int getTrillKey() {
		return this.trillKey;
	}

	// how many times the preset's timing windows it is judged with
	public double getWindowScale() {
		return (this.has(Rule.GRACE) ? 2 : 1);
	}
}
