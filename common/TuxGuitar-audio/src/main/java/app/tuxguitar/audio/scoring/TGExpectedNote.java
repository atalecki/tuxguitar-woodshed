package app.tuxguitar.audio.scoring;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import app.tuxguitar.song.models.TGScoredNote;

/**
 * A note of the tab track where a take is, as the take should hold it: the scored note (where it is in the tab, its
 * key), its start in seconds from the take's first sample, its written length in seconds as heard, and the rules its
 * effects bring (the README's table of tab effects): a bend's furthest point in cents above its key, a trill's other
 * key. Immutable.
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
		NEVER_LONG,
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
	private final int bend;
	private final int trillKey;

	// bend: the furthest point in cents from the key (BEND); trillKey: the trill's other key (TRILL)
	public TGExpectedNote(TGScoredNote note, double start, double length, Set<Rule> rules, int bend, int trillKey) {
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

	public int getBend() {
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
