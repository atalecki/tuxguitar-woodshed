package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.song.models.TGNoteVerdict;

/**
 * Judges the notes played in a take against the expected notes, by a preset (the README's Scoring glossary): the take's
 * tuning offset taken away from every pitch, each expected note in the order they start pairs with the nearest played
 * note at its pitch within its early/late limit, then, left without one, with the nearest of any pitch but an overtone (a
 * wrong pitch), else it is missed (a ghost note: not scored); a bend is right when it reaches its furthest point (with
 * vibrato: when its mean pitch while written there does, with the vibrato's tolerance); the played notes a slide, a trill or tremolo picking takes
 * in are not extra, nor is an overtone (a quieter note an octave, an octave and a fifth or two octaves above a louder
 * note it overlaps, or an octave below it); every other played note left is left over (an extra note when it starts inside the take's
 * measures). Times are judged in milliseconds to a tenth. A pure function.
 */
public final class TGJudge {

	// the vibrato's pitch is judged with this much more tolerance, in cents
	private static final double VIBRATO_TOLERANCE = 25;
	// the intervals an overtone is heard at from a louder note sounding (an octave, an octave and a fifth, two octaves
	// above; an octave below, as the real detector hears one under a low string), in cents, within so many cents
	private static final double[] OVERTONES = {1200, 1900, 2400, -1200};
	private static final double OVERTONE_TOLERANCE = 50;

	private final List<TGExpectedNote> expected;
	private final List<TGPlayedNote> played;
	private final TGScoringPreset preset;
	private final double tuning;
	private final TGPlayedNote[] atPitch;
	private final TGPlayedNote[] wrong;
	private final boolean[] taken;
	// the played notes that are overtones of louder ones they overlap
	private final boolean[] overtone;
	private final List<List<TGPlayedNote>> takenIn = new ArrayList<List<TGPlayedNote>>();

	private TGJudge(List<TGExpectedNote> expected, List<TGPlayedNote> played, TGScoringPreset preset) {
		this.expected = new ArrayList<TGExpectedNote>(expected);
		this.expected.sort(Comparator.comparingDouble(TGExpectedNote::getStart)
			.thenComparing(Comparator.comparingInt((TGExpectedNote note) -> note.getNote().getString()).reversed()));
		this.played = played;
		this.preset = preset;
		this.tuning = tuning(played);
		this.atPitch = new TGPlayedNote[this.expected.size()];
		this.wrong = new TGPlayedNote[this.expected.size()];
		this.taken = new boolean[played.size()];
		this.overtone = new boolean[played.size()];
		IntStream.range(0, played.size()).forEach(index -> this.overtone[index] = isOvertone(played.get(index), played));
		this.expected.forEach(note -> this.takenIn.add(new ArrayList<TGPlayedNote>()));
	}

	public static TGJudgement judge(List<TGExpectedNote> expected, List<TGPlayedNote> played, TGScoringPreset preset) {
		TGJudge judge = new TGJudge(expected, played, preset);
		judge.pair(judge.atPitch, (note, candidate) -> judge.isAtItsPitch(note, played.get(candidate)));
		judge.pair(judge.wrong, (note, candidate) -> !judge.overtone[candidate]);
		judge.takeIn();
		return new TGJudgement(judge.verdicts(), judge.extras(), judge.tuning);
	}

	// the median, over the played notes, of each one's cents from the nearest semitone; none without played notes
	static double tuning(List<TGPlayedNote> played) {
		if (played.isEmpty()) {
			return 0;
		}
		return TGPlayedNote.median(played.stream().mapToDouble(note -> note.getPitch() - 100 * Math.round(note.getPitch() / 100)).toArray());
	}

	/** Whether a played note (its index) may pair with an expected note. */
	private interface Fit {
		boolean fits(TGExpectedNote note, int candidate);
	}

	// each expected note not paired at its pitch, in order, pairs with the nearest played note not taken that fits,
	// within its early/late limit
	private void pair(TGPlayedNote[] pairs, Fit fit) {
		for (int index = 0; index < this.expected.size(); index++) {
			TGExpectedNote note = this.expected.get(index);
			int nearest = (this.atPitch[index] == null ? this.nearest(note, candidate -> fit.fits(note, candidate)) : -1);
			if (nearest >= 0) {
				this.taken[nearest] = true;
				pairs[index] = this.played.get(nearest);
			}
		}
	}

	// the first nearest wins: after one is found, only a strictly nearer one replaces it
	private int nearest(TGExpectedNote note, IntPredicate fits) {
		int nearest = -1;
		double within = note.getWindowScale() * this.preset.getLimit();
		for (int index = 0; index < this.played.size(); index++) {
			double off = Math.abs(ms(this.played.get(index).getStart() - note.getStart()));
			if (!this.taken[index] && off <= within && fits.test(index)) {
				nearest = index;
				within = Math.nextDown(off);
			}
		}
		return nearest;
	}

	// a dead note is at any pitch; a bend at its start pitch; a vibrato at its median with more tolerance
	private boolean isAtItsPitch(TGExpectedNote note, TGPlayedNote candidate) {
		if (note.has(Rule.DEAD)) {
			return true;
		}
		double pitch = (note.has(Rule.BEND) ? candidate.getStartPitch() : candidate.getPitch());
		double tolerance = this.preset.getTolerance() + this.vibrato(note);
		return this.isNear(pitch, note.getCents(), tolerance);
	}

	private boolean isNear(double played, double cents, double tolerance) {
		return Math.abs(played - this.tuning - cents) <= tolerance;
	}

	// the played notes not taken that start while a slide (any), a trill (at either of its pitches) or tremolo picking
	// (at its pitch) paired at its pitch sounds
	private void takeIn() {
		for (int index = 0; index < this.expected.size(); index++) {
			TGExpectedNote note = this.expected.get(index);
			for (int candidate = 0; candidate < this.played.size() && this.atPitch[index] != null; candidate++) {
				TGPlayedNote played = this.played.get(candidate);
				if (!this.taken[candidate] && this.sounds(note, played.getStart()) && this.takesIn(note, played)) {
					this.taken[candidate] = true;
					this.takenIn.get(index).add(played);
				}
			}
		}
	}

	private boolean sounds(TGExpectedNote note, double moment) {
		return (moment >= note.getStart() && moment < note.getStart() + note.getLength());
	}

	private boolean takesIn(TGExpectedNote note, TGPlayedNote played) {
		double tolerance = this.preset.getTolerance();
		boolean atItsPitch = this.isNear(played.getPitch(), note.getCents(), tolerance);
		boolean atTrillPitch = note.has(Rule.TRILL) && this.isNear(played.getPitch(), note.getTrillKey() * 100, tolerance);
		return note.has(Rule.SLIDE) || ((note.has(Rule.TRILL) || note.has(Rule.TREMOLO_PICKING)) && atItsPitch) || atTrillPitch;
	}

	private List<TGNoteVerdict> verdicts() {
		List<TGNoteVerdict> verdicts = new ArrayList<TGNoteVerdict>();
		for (int index = 0; index < this.expected.size(); index++) {
			verdicts.add(this.verdict(index));
		}
		return verdicts;
	}

	private TGNoteVerdict verdict(int index) {
		TGExpectedNote note = this.expected.get(index);
		if (this.atPitch[index] != null) {
			return this.played(note, this.atPitch[index], this.takenIn.get(index));
		}
		if (this.wrong[index] != null) {
			return TGNoteVerdict.wrongPitch(note.getNote(), TGNoteVerdict.WrongPitch.PLAYED, this.cents(this.wrong[index].getPitch()), note.getCents());
		}
		return (note.has(Rule.GHOST) ? TGNoteVerdict.notScored(note.getNote()) : TGNoteVerdict.missed(note.getNote()));
	}

	// a note played at its pitch: a bend that does not reach its furthest point, or a trill without its other pitch, is a
	// wrong pitch; else its credits
	private TGNoteVerdict played(TGExpectedNote note, TGPlayedNote played, List<TGPlayedNote> takenIn) {
		int bent = note.getCents() + note.getBend();
		double reached = this.reached(note, played);
		if (note.has(Rule.BEND) && Math.abs(reached - bent) > this.preset.getTolerance() + this.vibrato(note)) {
			return TGNoteVerdict.wrongPitch(note.getNote(), TGNoteVerdict.WrongPitch.BENT, (int) Math.round(reached), bent);
		}
		if (note.has(Rule.TRILL) && takenIn.stream().noneMatch(other -> this.isNear(other.getPitch(), note.getTrillKey() * 100, this.preset.getTolerance()))) {
			return TGNoteVerdict.wrongPitch(note.getNote(), TGNoteVerdict.WrongPitch.TRILL_WITHOUT, note.getTrillKey() * 100, note.getCents());
		}
		double offset = ms(played.getStart() - note.getStart());
		double held = ms(this.chordHeld(note)) / ms(note.getLength());
		return TGNoteVerdict.played(note.getNote(), offset, this.timingCredit(note, Math.abs(offset)), held, this.lengthCredit(note, held));
	}

	// how far a bend reached, the tuning taken away: the furthest the played pitch goes its way; with vibrato, the mean of
	// the played pitch while the bend is written at its furthest point, so the vibrato's swing evens out
	private double reached(TGExpectedNote note, TGPlayedNote played) {
		TGExpectedNote.Bend hold = note.getBendHold();
		return (note.has(Rule.VIBRATO) ? played.getMean(hold.getFrom(), hold.getTo()) : played.getFurthest(note.getBend() > 0)) - this.tuning;
	}

	// the vibrato's added pitch tolerance: none without vibrato
	private double vibrato(TGExpectedNote note) {
		return (note.has(Rule.VIBRATO) ? VIBRATO_TOLERANCE : 0);
	}

	// 1 within the on-time window; beyond it, falling in a straight line to 0 at the early/late limit
	private double timingCredit(TGExpectedNote note, double off) {
		double onTime = note.getWindowScale() * this.preset.getOnTime();
		double limit = note.getWindowScale() * this.preset.getLimit();
		return (off <= onTime ? 1 : Math.max(0, 1 - (off - onTime) / (limit - onTime)));
	}

	// how long the note was held: of a chord (the expected notes starting with it), the longest held of its notes
	// played at their pitch, since its top strings fade first
	private double chordHeld(TGExpectedNote note) {
		return IntStream.range(0, this.expected.size()).filter(index -> this.atPitch[index] != null && this.expected.get(index).getStart() == note.getStart())
			.mapToDouble(index -> this.atPitch[index].getHeld()).max().getAsDouble();
	}

	// 1 held at least the preset's shortest share (or not judged on length, or never short); held shorter, held over that
	// share. No note is judged long: every note may ring
	private double lengthCredit(TGExpectedNote note, double held) {
		boolean judged = note.getNote().isJudgedOnLength() && !note.has(Rule.NEVER_SHORT);
		return (judged && held < this.preset.getShortest() ? held / this.preset.getShortest() : 1);
	}

	// the played notes neither paired nor taken in, but for overtones
	private List<TGPlayedNote> extras() {
		List<TGPlayedNote> extras = new ArrayList<TGPlayedNote>();
		for (int index = 0; index < this.played.size(); index++) {
			if (!this.taken[index] && !this.overtone[index]) {
				extras.add(this.played.get(index));
			}
		}
		return extras;
	}

	// whether a louder played note sounds at the same moment (they overlap), an overtone's interval from it
	private static boolean isOvertone(TGPlayedNote note, List<TGPlayedNote> played) {
		return played.stream().anyMatch(other -> other.getLoudness() > note.getLoudness() && overlap(other, note) && isOvertoneInterval(note.getPitch() - other.getPitch()));
	}

	private static boolean overlap(TGPlayedNote one, TGPlayedNote other) {
		return one.getStart() < other.getEnd() && other.getStart() < one.getEnd();
	}

	// 12, 19 or 24 semitones up, or 12 down, within OVERTONE_TOLERANCE cents
	private static boolean isOvertoneInterval(double cents) {
		return Arrays.stream(OVERTONES).anyMatch(overtone -> Math.abs(cents - overtone) <= OVERTONE_TOLERANCE);
	}

	// a pitch with the tuning taken away, to the cent
	private int cents(double pitch) {
		return (int) Math.round(pitch - this.tuning);
	}

	// seconds in milliseconds, to a tenth
	static double ms(double seconds) {
		return Math.round(seconds * 10000) / 10.0;
	}
}
