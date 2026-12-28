package app.tuxguitar.audio.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.util.TGMessagesManager;

/**
 * A take's result read as the README's Scoring glossary writes it (a verdict and the tuning in TuxGuitar's language, the
 * English words the glossary's): the score reading (saying in which measures the tab
 * has changed since scoring, TGTabChange), the measures reading, a verdict, the verdicts reading (of a measure that
 * has changed: "changed since scoring"), the extra notes reading, the tuning reading and when it was scored. Notes are named with sharps, octave from C (E4
 * = MIDI 64); positions are `m<measure>b<beat>`, a beat being the unit of the measure's time signature. Scores are read
 * rounded to whole numbers, halves up; milliseconds rounded to 5.
 */
public final class TGScoreReadings {

	private static final String[] NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
	// a tuning offset under this many cents is in tune
	private static final double IN_TUNE = 10;

	/** Words of the readings in TuxGuitar's language (audio.scoring.verdict.*, audio.scoring.tuning.*), {0} and {1} filled in. */
	static final class Words {
		private final String key;

		Words(String key) {
			this.key = key;
		}

		String say(Object... arguments) {
			return TGMessagesManager.getProperty(this.key, arguments);
		}
	}

	static final Words RIGHT = new Words("audio.scoring.verdict.right");
	static final Words EARLY = new Words("audio.scoring.verdict.early");
	static final Words LATE = new Words("audio.scoring.verdict.late");
	static final Words SHORT = new Words("audio.scoring.verdict.short");
	static final Words WRONG_PITCH = new Words("audio.scoring.verdict.wrong-pitch");
	static final Words BENT = new Words("audio.scoring.verdict.bent");
	static final Words TRILL_WITHOUT = new Words("audio.scoring.verdict.trill-without");
	static final Words CENTS = new Words("audio.scoring.verdict.cents");
	static final Words MISSED = new Words("audio.scoring.verdict.missed");
	static final Words NOT_SCORED = new Words("audio.scoring.verdict.not-scored");
	static final Words CHANGED = new Words("audio.scoring.verdict.changed");
	static final Words NO_NOTES = new Words("audio.scoring.result.no-notes");
	static final Words IN_TUNE_WORDS = new Words("audio.scoring.tuning.in-tune");
	static final Words FLAT = new Words("audio.scoring.tuning.flat");
	static final Words SHARP = new Words("audio.scoring.tuning.sharp");

	private TGScoreReadings() {
	}

	// "score 99: pitch 100, timing 97, length 100; against track 1, Normal", the tab not having changed since
	public static String score(TGTakeScore score) {
		return score(score, java.util.Collections.emptyList());
	}

	// "score 99: pitch 100, timing 97, length 100; against track 1, Normal", then, the tab having changed in measures
	// since scoring, "; the tab has changed in measure 2 since" (or "measures 2, 3")
	public static String score(TGTakeScore score, List<Integer> changed) {
		return "score " + whole(TGScoreTotals.score(score)) + ": pitch " + whole(TGScoreTotals.pitch(score)) + ", timing " + whole(TGScoreTotals.timing(score))
			+ ", length " + whole(TGScoreTotals.length(score)) + "; against track " + score.getTabTrack() + ", " + score.getPreset() + changedSince(changed);
	}

	private static String changedSince(List<Integer> changed) {
		String measures = changed.stream().map(String::valueOf).collect(Collectors.joining(", "));
		return (changed.isEmpty() ? "" : "; the tab has changed in measure" + (changed.size() > 1 ? "s " : " ") + measures + " since");
	}

	// the verdicts of the measure's expected notes; "changed since scoring" when its tab has changed since
	public static String verdicts(TGSong song, TGTakeScore score, int measure, List<Integer> changed) {
		List<TGNoteVerdict> verdicts = score.getVerdicts().stream().filter(verdict -> verdict.getNote().getMeasure() == measure).collect(Collectors.toList());
		return (changed.contains(measure) ? CHANGED.say() : verdicts(song, verdicts));
	}

	// "2026-11-23 10:15": when it was scored, by the clock of the zone
	public static String scoredAt(TGTakeScore score, ZoneId zone) {
		return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(score.getScoredAt()).atZone(zone));
	}

	// "m1: 100, m2: 83" for each measure given; a measure without expected notes reads "none"
	public static String measures(TGTakeScore score, List<Integer> measures) {
		List<String> read = new ArrayList<String>();
		for (int measure : measures) {
			double value = TGScoreTotals.measure(score, measure);
			read.add("m" + measure + ": " + measure(value));
		}
		return String.join(", ", read);
	}

	// a measure's score, rounded; "none" without expected notes
	static String measure(double value) {
		return (Double.isNaN(value) ? NO_NOTES.say() : Long.toString(whole(value)));
	}

	// "m1b2 1:2 right, m1b3 1:3 missed": each verdict's note and verdict
	public static String verdicts(TGSong song, List<TGNoteVerdict> verdicts) {
		return join(verdicts, verdict -> name(song, verdict.getNote()) + " " + verdict(verdict));
	}

	// "m1b2 1:2", a grace note "m1b2 grace 1:4"
	public static String name(TGSong song, TGScoredNote note) {
		return position(song.getMeasureHeader(note.getMeasure() - 1), note.getBeat()) + (note.isGrace() ? " grace " : " ") + note.getString() + ":" + note.getFret();
	}

	public static String verdict(TGNoteVerdict verdict) {
		switch (verdict.getKind()) {
		case PLAYED:
			return played((TGNoteVerdict.Played) verdict);
		case WRONG_PITCH:
			return wrongPitch((TGNoteVerdict.WrongPitched) verdict);
		case MISSED:
			return MISSED.say();
		default:
			return NOT_SCORED.say();
		}
	}

	// "right", or what is off: "late 100 ms, short 60%"
	private static String played(TGNoteVerdict.Played verdict) {
		List<String> off = new ArrayList<String>();
		if (verdict.getTimingCredit() < 1) {
			off.add((verdict.getOffset() > 0 ? LATE : EARLY).say(fives(Math.abs(verdict.getOffset()))));
		}
		if (verdict.getLengthCredit() < 1) {
			off.add(SHORT.say(Math.round(verdict.getHeld() * 100)));
		}
		return (off.isEmpty() ? RIGHT.say() : String.join(", ", off));
	}

	private static String wrongPitch(TGNoteVerdict.WrongPitched verdict) {
		int played = verdict.getPlayedCents();
		switch (verdict.getWhy()) {
		case BENT:
			return BENT.say(note(played), note(verdict.getExpectedCents()));
		case TRILL_WITHOUT:
			return TRILL_WITHOUT.say(note(played));
		default:
			return WRONG_PITCH.say(note(played) + nearby(played, verdict.getExpectedCents()));
		}
	}

	// within a semitone of the expected pitch, how far from its own nearest semitone: " +40 cents"
	private static String nearby(int played, int expected) {
		long off = played - 100 * Math.round(played / 100.0);
		return (Math.abs(played - expected) < 100 && off != 0 ? " " + CENTS.say((off > 0 ? "+" : "-") + Math.abs(off)) : "");
	}

	// "A4 at m2b3 +100 ms, F#4 at m1b2 +160 ms", or "none"
	public static String extraNotes(TGSong song, TGTakeScore score) {
		List<TGExtraNote> extras = score.getExtraNotes();
		return (extras.isEmpty() ? "none" : join(extras, extra -> note(extra.getCents()) + " at " + position(song.getMeasureHeader(extra.getMeasure() - 1), extra.getBeat())
			+ " +" + fives(extra.getOffset()) + " ms"));
	}

	// "in tune" under 10 cents, else "about 20 cents flat" (or sharp)
	public static String tuning(double tuning) {
		return (Math.abs(tuning) < IN_TUNE ? IN_TUNE_WORDS.say() : (tuning < 0 ? FLAT : SHARP).say(fives(Math.abs(tuning))));
	}

	// the nearest semitone of a pitch in cents, named: "F#4"
	public static String note(int cents) {
		int key = (int) Math.round(cents / 100.0);
		return NAMES[Math.floorMod(key, 12)] + (Math.floorDiv(key, 12) - 1);
	}

	// "m2b3", "m2b2.5"
	static String position(TGMeasureHeader header, long tick) {
		BigDecimal beat = BigDecimal.valueOf(tick).divide(BigDecimal.valueOf(header.getTimeSignature().getDenominator().getTime()), 3, RoundingMode.HALF_UP).add(BigDecimal.ONE);
		return "m" + header.getNumber() + "b" + beat.stripTrailingZeros().toPlainString();
	}

	private static <T> String join(List<T> items, Function<T, String> reading) {
		List<String> read = new ArrayList<String>();
		items.forEach(item -> read.add(reading.apply(item)));
		return String.join(", ", read);
	}

	// rounded to a whole number, halves up
	public static long whole(double value) {
		return (long) Math.floor(value + 0.5);
	}

	// rounded to 5
	static long fives(double value) {
		return 5 * whole(value / 5);
	}
}
