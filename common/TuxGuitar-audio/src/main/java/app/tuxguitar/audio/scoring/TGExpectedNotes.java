package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.player.base.MidiNoteSound;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectTremoloBar;

/**
 * The expected notes of a tab track where a take is: each note of the measures the take holds, from where the take
 * starts in its first measure to where it ends in its last, that TuxGuitar plays (a tied note is not played: it
 * lengthens the note it continues), at the key it plays it (MidiNoteSound: fret, string tuning, the track's
 * transposition, a harmonic's), starting where TuxGuitar plays it in the take (its beat as its measure's triplet feel
 * swings it, delayed by its string's place in its beat's stroke), its written length how long it sounds (as the triplet
 * feel plays it, through ties and letting ring, staccato halved, the stroke's delay taken off) at the tempo the take
 * was recorded at; a grace note is a note of its own where TuxGuitar plays it. In the order they start, a lower string
 * first.
 */
public final class TGExpectedNotes {

	private static final Comparator<TGExpectedNote> ORDER = Comparator.comparingDouble(TGExpectedNote::getStart)
		.thenComparing(Comparator.comparingInt((TGExpectedNote note) -> note.getNote().getString()).reversed());

	// the rules each effect brings
	private static final Map<Rule, Predicate<TGNoteEffect>> RULES = new LinkedHashMap<Rule, Predicate<TGNoteEffect>>();

	static {
		RULES.put(Rule.DEAD, TGNoteEffect::isDeadNote);
		RULES.put(Rule.GHOST, TGNoteEffect::isGhostNote);
		RULES.put(Rule.NEVER_SHORT, effect -> effect.isPalmMute() || effect.isSlide());
		RULES.put(Rule.VIBRATO, TGNoteEffect::isVibrato);
		RULES.put(Rule.SLIDE, TGNoteEffect::isSlide);
		RULES.put(Rule.TRILL, TGNoteEffect::isTrill);
		RULES.put(Rule.TREMOLO_PICKING, TGNoteEffect::isTremoloPicking);
		RULES.put(Rule.BEND, effect -> effect.isBend() || effect.isTremoloBar());
	}

	private final TGTrack tab;
	private final TGTakePlacement placement;
	private final List<TGExpectedNote> notes = new ArrayList<TGExpectedNote>();

	private TGExpectedNotes(TGTrack tab, TGTakePlacement placement) {
		this.tab = tab;
		this.placement = placement;
	}

	public static List<TGExpectedNote> of(TGTrack tab, TGTakePlacement placement) {
		TGExpectedNotes expected = new TGExpectedNotes(tab, placement);
		for (int placed = 0; placed < placement.count(); placed++) {
			expected.measure(placed, tab.getMeasure(placement.indexOf(placed)));
		}
		expected.notes.sort(ORDER);
		return expected.notes;
	}

	// the notes of the beats of the measure where the take is
	private void measure(int placed, TGMeasure measure) {
		for (int index = 0; index < measure.countBeats(); index++) {
			TGBeat beat = measure.getBeat(index);
			long tick = beat.getStart() - measure.getStart();
			if (tick >= this.placement.getClip(placed).getStart() && tick < this.placement.getClip(placed).getEnd()) {
				this.beat(placed, index, beat, tick);
			}
		}
	}

	private void beat(int placed, int index, TGBeat beat, long tick) {
		int[] strokes = MidiNoteSound.strokes(beat, this.tab.stringCount());
		for (int voice = 0; voice < beat.countVoices(); voice++) {
			MidiNoteSound.BeatTicks played = MidiNoteSound.played(beat.getVoice(voice), index);
			for (TGNote note : beat.getVoice(voice).getNotes()) {
				if (!note.isTiedNote()) {
					this.note(placed, index, note, tick, new Sounded(played.getStart() - beat.getMeasure().getStart(), played.getDuration(), strokes));
				}
			}
		}
	}

	/** Where a note's beat is played, in ticks from its measure's start, and for how long; its beat's stroke. */
	private static final class Sounded {
		private final long start;
		private final long duration;
		private final int[] strokes;

		Sounded(long start, long duration, int[] strokes) {
			this.start = start;
			this.duration = duration;
			this.strokes = strokes;
		}
	}

	// tick: where its beat is written; sounded: where it is played
	private void note(int placed, int index, TGNote note, long tick, Sounded sounded) {
		TGNoteEffect effect = note.getEffect();
		int key = MidiNoteSound.fretKey(this.tab, note, note.getValue());
		key = (effect.isHarmonic() ? MidiNoteSound.harmonicKey(key, note) : key);
		long start = MidiNoteSound.strokeStart(note, sounded.start, sounded.strokes);
		long ticks = MidiNoteSound.sounding(this.tab, note, this.placement, placed, index, sounded.duration);
		ticks = MidiNoteSound.strokeDuration(note, (effect.isStaccato() ? MidiNoteSound.staccato(ticks) : ticks), sounded.strokes);
		long delay = (effect.isGrace() ? this.grace(placed, note, tick, start) : 0);
		Set<Rule> rules = rules(effect);
		int measure = this.placement.getHeader(placed).getNumber();
		this.notes.add(new TGExpectedNote(TGExpectedNote.scored(measure, tick, note.getString(), note.getValue(), key, rules),
			this.placement.seconds(placed, start + delay), this.placement.duration(placed, ticks - delay), rules, bend(effect), this.trillKey(note)));
	}

	// the note's grace note (its note written at the tick, played at start), before where its note is played or on it;
	// returns how much later that makes the note start
	private long grace(int placed, TGNote note, long tick, long start) {
		TGEffectGrace grace = note.getEffect().getGrace();
		long length = grace.getDurationTime();
		boolean onBeat = MidiNoteSound.isGraceOnBeat(grace, this.placement.getHeader(placed).getStart() + start);
		Set<Rule> rules = EnumSet.of(Rule.GRACE);
		int key = MidiNoteSound.fretKey(this.tab, note, grace.getFret());
		this.notes.add(new TGExpectedNote(TGExpectedNote.scored(this.placement.getHeader(placed).getNumber(), tick, note.getString(), grace.getFret(), key, rules),
			this.placement.seconds(placed, onBeat ? start : start - length), this.placement.duration(placed, length), rules, TGExpectedNote.Bend.NONE, 0));
		return (onBeat ? length : 0);
	}

	private static Set<Rule> rules(TGNoteEffect effect) {
		Set<Rule> rules = EnumSet.noneOf(Rule.class);
		RULES.forEach((rule, brings) -> {
			if (brings.test(effect)) {
				rules.add(rule);
			}
		});
		return rules;
	}

	// a bend's (a point counts quarter tones) or a tremolo bar's (a point counts semitones) furthest point, in cents, and
	// where it is held there (positions count to 12)
	private static TGExpectedNote.Bend bend(TGNoteEffect effect) {
		if (effect.isBend()) {
			return furthest(effect.getBend().getPoints(), point -> point.getValue() * 100 / (2 * TGEffectBend.SEMITONE_LENGTH), TGEffectBend.BendPoint::getPosition,
				TGEffectBend.MAX_POSITION_LENGTH);
		}
		return (effect.isTremoloBar() ? furthest(effect.getTremoloBar().getPoints(), point -> point.getValue() * 100, TGEffectTremoloBar.TremoloBarPoint::getPosition,
			TGEffectTremoloBar.MAX_POSITION_LENGTH) : TGExpectedNote.Bend.NONE);
	}

	// the first point furthest from the key, held to the last point of the run at its value after it
	private static <P> TGExpectedNote.Bend furthest(List<P> points, ToIntFunction<P> cents, ToIntFunction<P> position, double positions) {
		int first = 0;
		for (int index = 0; index < points.size(); index++) {
			first = (Math.abs(cents.applyAsInt(points.get(index))) > Math.abs(cents.applyAsInt(points.get(first))) ? index : first);
		}
		int value = cents.applyAsInt(points.get(first));
		int last = first;
		while (last + 1 < points.size() && cents.applyAsInt(points.get(last + 1)) == value) {
			last++;
		}
		return new TGExpectedNote.Bend(value, position.applyAsInt(points.get(first)) / positions, position.applyAsInt(points.get(last)) / positions);
	}

	private int trillKey(TGNote note) {
		return (note.getEffect().isTrill() ? MidiNoteSound.fretKey(this.tab, note, note.getEffect().getTrill().getFret()) : 0);
	}
}
