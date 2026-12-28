package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.tuxguitar.audio.TGCountIn;
import app.tuxguitar.audio.TGPlayedMeasure;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.scoring.TGExpectedNote;
import app.tuxguitar.audio.scoring.TGExpectedNotes;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiSequenceHandler;
import app.tuxguitar.player.base.MidiSequenceParser;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTimeSignature;
import app.tuxguitar.song.models.TGTrack;

/**
 * What the player plays, as the scoring features write it (the README's "Played notes"), turned into tones on the
 * device's clock along a timeline of what is about to be played: "the notes of track <n>" is each expected note of the
 * track as a tone at its pitch, from where it should start, held for its written length less 10 ms, as the player
 * hears it at the output (so it lands on the beat in a take); one stretch of song time without a jump (a pass) after
 * the other. Changed by "with <name>'s note <change>" (or "grace note"), "without <name>'s note" (", on string <s>";
 * two notes: "without <name>'s and <name>'s notes"),
 * "and a <note> at <position> +<n> ms for an eighth", ", <c> cents flat"; "<played> on the first pass and <played> on
 * the second"; "pass by pass: <played>; <played>; ..." (the last on every pass after it); "an A4 on the third Count In click for an eighth, then <played>".
 */
final class Performance {

	private static final Pattern PASSES = Pattern.compile("(.+) on the first pass and (.+) on the second");
	private static final Pattern PASS_BY_PASS = Pattern.compile("pass by pass: (.+)");
	private static final Pattern COUNT_IN = Pattern.compile("an? ([A-G]#?\\d) on the third Count In click for an eighth, then (.+)");
	private static final Pattern NOTES = Pattern.compile("the notes of track (\\d+)(.*)");
	private static final Pattern PLAYBACK = Pattern.compile("the notes TuxGuitar plays for track (\\d+)");
	private static final Pattern FLAT = Pattern.compile(", (\\d+) cents flat");
	private static final Pattern WITH = Pattern.compile(" with (m\\d+b[\\d.]+)'s (note|grace note)(?: on string (\\d+))? (.+)");
	private static final Pattern WITHOUT = Pattern.compile(" without (m\\d+b[\\d.]+)'s (?:and (m\\d+b[\\d.]+)'s notes|note(?: on string (\\d+))?)");
	private static final Pattern EXTRA = Pattern.compile(" and an? (quiet )?([A-G]#?\\d) at (m\\d+b[\\d.]+) \\+(\\d+) ms for an eighth");
	private static final Pattern NOTE_NAME = Pattern.compile("([A-G]#?)(\\d)");
	private static final String[] NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
	// a tone is held this much less than its written length, so repeated notes are heard apart
	private static final double APART = 0.010;

	private final AudioWorld world;
	private final TGTimeline timeline;
	// the device's clock where the timeline starts
	private final long clock;
	private final int sampleRate;
	private final PlayerTones tones = new PlayerTones();

	private Performance(AudioWorld world, TGTimeline timeline, long clock) {
		this.world = world;
		this.timeline = timeline;
		this.clock = clock;
		this.sampleRate = timeline.getSampleRate();
	}

	// the tones of what the player plays along the timeline
	static PlayerTones play(AudioWorld world, TGTimeline timeline, String text) {
		return play(world, timeline, timeline.getClock(), text);
	}

	// the same, the timeline starting at the device's clock given (live: where it starts playing)
	static PlayerTones play(AudioWorld world, TGTimeline timeline, long clock, String text) {
		Performance performance = new Performance(world, timeline, clock);
		List<String> passes = passes(text);
		List<Integer> firsts = performance.stretches();
		for (int stretch = 0; stretch < firsts.size() - 1; stretch++) {
			performance.stretch(firsts.get(stretch), firsts.get(stretch + 1) - 1, passes.get(Math.min(stretch, passes.size() - 1)));
		}
		return performance.tones;
	}

	// the tones of what the player plays over one turn of the timeline (by index), the timeline starting at the device's
	// clock given: a pass played as it is laid
	static PlayerTones playTurn(AudioWorld world, TGTimeline timeline, long clock, int turn, String text) {
		Performance performance = new Performance(world, timeline, clock);
		performance.stretch(timeline.firstOf(turn), timeline.firstOf(turn + 1) - 1, text);
		return performance.tones;
	}

	// what is played on each pass: the same on all, on the first and on the others, or pass by pass (joined by "; "),
	// the last on the passes after it
	static List<String> passes(String text) {
		Matcher passes = PASSES.matcher(text);
		Matcher passByPass = PASS_BY_PASS.matcher(text);
		if (passByPass.matches()) {
			return Arrays.asList(passByPass.group(1).split("; "));
		}
		return (passes.matches() ? Arrays.asList(passes.group(1), passes.group(2)) : Arrays.asList(text));
	}

	// the first measure of each stretch, then the number of measures
	private List<Integer> stretches() {
		List<Integer> firsts = IntStream.range(0, this.timeline.count()).filter(this::startsStretch).boxed().collect(Collectors.toList());
		firsts.add(this.timeline.count());
		return firsts;
	}

	private boolean startsStretch(int index) {
		return (index == 0 || this.timeline.get(index).isJump());
	}

	private void stretch(int first, int last, String text) {
		String playing = this.afterTheCountIn(text);
		TGTakePlacement placement = this.placement(first, last);
		long base = this.clock + this.timeline.start(first);
		Matcher playback = PLAYBACK.matcher(playing);
		if (playback.matches()) {
			this.playback(this.world.track(Integer.parseInt(playback.group(1))), placement, base);
			return;
		}
		Matcher notes = matching(NOTES, playing);
		TGTrack track = this.world.track(Integer.parseInt(notes.group(1)));
		Played played = new Played(track, placement, base, notes.group(2));
		TGExpectedNotes.of(track, placement).forEach(played::note);
		played.extra();
	}

	// "the notes TuxGuitar plays for track <n>": each note TuxGuitar's playback sounds for the track (MidiSequenceParser)
	// in the measures of the stretch, as a tone at its key from its start, held for its length less APART; a song
	// without repeats, so a note is in the measure whose ticks hold its start
	private void playback(TGTrack track, TGTakePlacement placement, long base) {
		PlaybackNotes notes = new PlaybackNotes(track.getNumber(), this.world.song().countTracks() + 2);
		new MidiSequenceParser(this.world.song(), this.world.fixture().songManager, MidiSequenceParser.NO_CONTROL_CHANGE_PROGRAM_CHANGE).parse(notes);
		for (long[] note : notes.played) {
			for (int placed = 0; placed < placement.count(); placed++) {
				long from = placement.getHeader(placed).getStart();
				if (note[0] >= from && note[0] < from + placement.getHeader(placed).getLength()) {
					int count = samples(placement.duration(placed, note[1] - note[0]) - APART);
					this.tones.add(new PlayerTones.Tone(base + samples(placement.seconds(placed, note[0] - from)), count, seconds -> note[2] * 100.0, this.sampleRate));
				}
			}
		}
	}

	/** The notes a track sounds, as the parser sends them: each one's start and end tick and its key. */
	private static final class PlaybackNotes extends MidiSequenceHandler {

		private final int track;
		private final Map<String, Long> sounding = new HashMap<String, Long>();
		final List<long[]> played = new ArrayList<long[]>();

		PlaybackNotes(int track, int tracks) {
			super(tracks);
			this.track = track;
		}

		public void addNoteOn(long tick, int track, int channel, int note, int velocity, int voice, boolean bendMode) {
			if (track == this.track) {
				this.sounding.put(note + "/" + voice, tick);
			}
		}

		public void addNoteOff(long tick, int track, int channel, int note, int velocity, int voice, boolean bendMode) {
			Long start = (track == this.track ? this.sounding.remove(note + "/" + voice) : null);
			if (start != null) {
				this.played.add(new long[] {start, tick, note});
			}
		}

		public void addPitchBend(long tick, int track, int channel, int value, int voice, boolean bendMode) {
			// a tone's pitch is its key
		}

		public void addControlChange(long tick, int track, int channel, int controller, int value) {
			// not a note
		}

		public void addProgramChange(long tick, int track, int channel, int instrument) {
			// not a note
		}

		public void addTempoInUSQ(long tick, int track, int usq) {
			// the placement has the tempo
		}

		public void addTrackName(long tick, int track, String name) {
			// not a note
		}

		public void addTimeSignature(long tick, int track, TGTimeSignature ts) {
			// not a note
		}

		public void notifyFinish() {
			// every note has ended
		}
	}

	// what is played after a note on the Count In, which it plays
	private String afterTheCountIn(String text) {
		Matcher countIn = COUNT_IN.matcher(text);
		return (countIn.matches() ? this.countIn(countIn) : text);
	}

	// the matcher of the text, which must match
	private static Matcher matching(Pattern pattern, String text) {
		Matcher matcher = pattern.matcher(text);
		if (!matcher.matches()) {
			throw new IllegalArgumentException(text);
		}
		return matcher;
	}

	// the measures of the stretch as a take of them would hold them
	private TGTakePlacement placement(int first, int last) {
		return TGTakePlacement.of(new TGTake(0, new float[0], this.sampleRate), this.timeline, first, last);
	}

	// a tone on the third Count In click before the first measure, for an eighth at its tempo
	// ("a <note> on the third Count In click for an eighth, then <played>"); returns what is played then
	private String countIn(Matcher played) {
		double cents = cents(played.group(1));
		List<TGPlayedMeasure> measures = new ArrayList<TGPlayedMeasure>();
		measures.add(this.timeline.get(0));
		TGCountIn countIn = TGCountIn.before(MidiPlayer.getInstance(this.world.fixture().context).getCountDown(), measures, this.sampleRate);
		long[] clicks = countIn.clicks(this.clock + this.timeline.start(0) - countIn.length()).positions();
		double eighth = 30.0 / this.timeline.get(0).getTempo();
		this.tones.add(new PlayerTones.Tone(clicks[2], this.samples(eighth - APART), seconds -> cents, this.sampleRate));
		return played.group(2);
	}

	private int samples(double seconds) {
		return (int) Math.round(seconds * this.sampleRate);
	}

	/** The notes of a track along a stretch, as changed. */
	private final class Played {

		private final TGTrack track;
		private final TGTakePlacement placement;
		private final long base;
		private final String change;
		private final double flat;
		// the note the change names, and what it does to it (none: no note is changed)
		private Predicate<TGExpectedNote> named = note -> false;
		private BiConsumer<Tone, TGExpectedNote> changing;

		Played(TGTrack track, TGTakePlacement placement, long base, String change) {
			this.track = track;
			this.placement = placement;
			this.base = base;
			// an extra note comes last: "with m1b2's note 100 ms late and an A4 at m2b3 +100 ms for an eighth"
			Matcher extra = EXTRA.matcher(change);
			int cut = (extra.find() ? extra.start() : change.length());
			this.change = change.substring(cut);
			String changes = change.substring(0, cut);
			Matcher flat = FLAT.matcher(changes);
			this.flat = (flat.matches() ? Double.parseDouble(flat.group(1)) : 0);
			this.with(WITH.matcher(changes));
			this.without(WITHOUT.matcher(changes));
		}

		// "with m1b2's note <changes>", or "grace note"
		private void with(Matcher with) {
			if (with.matches()) {
				this.named = note -> this.isWith(note, with);
				this.changing = (tone, note) -> Changes.apply(with.group(4), tone, this.track, note, this.sixteenth(note));
			}
		}

		// "without m1b2's note", or "on string <s>"
		private void without(Matcher without) {
			if (without.matches()) {
				this.named = note -> this.isWithout(note, without);
				this.changing = (tone, note) -> tone.leaveOut();
			}
		}

		// the note named, on the string named if one is
		private boolean isWith(TGExpectedNote note, Matcher with) {
			return this.is(note, with.group(1), with.group(2).equals("grace note")) && this.onString(note, with.group(3));
		}

		private boolean isWithout(TGExpectedNote note, Matcher without) {
			return this.isEither(note, without.group(1), without.group(2)) && this.onString(note, without.group(3));
		}

		// whether the note is at one of the positions named ("without m1b2's and m1b3's notes"; the second: null for none)
		private boolean isEither(TGExpectedNote note, String position, String other) {
			return Stream.of(position, other).anyMatch(named -> named != null && this.is(note, named, false));
		}

		void note(TGExpectedNote note) {
			Tone tone = new Tone(this.base + samples(note.getStart()), samples(note.getLength() - APART), note.getCents() - this.flat, sampleRate);
			if (this.named.test(note)) {
				this.changing.accept(tone, note);
			}
			tone.play(tones);
		}

		// whether the note is the one named: its position, grace or not
		private boolean is(TGExpectedNote note, String position, boolean grace) {
			TGScoredNote scored = note.getNote();
			return position(scored.getMeasure(), scored.getBeat()).equals(position) && scored.isGrace() == grace;
		}

		// on the string given, if one is
		private boolean onString(TGExpectedNote note, String string) {
			return (string == null || note.getNote().getString() == Integer.parseInt(string));
		}

		private String position(int measure, long tick) {
			long beat = this.header(measure).getTimeSignature().getDenominator().getTime();
			return "m" + measure + "b" + new java.math.BigDecimal(tick).divide(new java.math.BigDecimal(beat)).add(java.math.BigDecimal.ONE).stripTrailingZeros().toPlainString();
		}

		private TGMeasureHeader header(int measure) {
			return world.song().getMeasureHeader(measure - 1);
		}

		// a sixteenth where the note is, as heard
		private double sixteenth(TGExpectedNote note) {
			return this.placement.duration(this.placed(note.getNote().getMeasure()), TGDuration.QUARTER_TIME / 4);
		}

		private int placed(int measure) {
			int placed = 0;
			while (this.placement.getHeader(placed).getNumber() != measure) {
				placed++;
			}
			return placed;
		}

		// "and an A4 at m2b3 +100 ms for an eighth"
		void extra() {
			Matcher extra = EXTRA.matcher(this.change);
			if (extra.matches()) {
				SongPosition position = SongPosition.parse(extra.group(3));
				int placed = this.placed(position.measure());
				long tick = position.tick(world.song()) - this.header(position.measure()).getStart();
				double start = this.placement.seconds(placed, tick) + Double.parseDouble(extra.group(4)) / 1000;
				double eighth = this.placement.duration(placed, TGDuration.QUARTER_TIME / 2);
				Tone tone = new Tone(this.base + samples(start), samples(eighth - APART), cents(extra.group(2)), sampleRate);
				tone.level = level(extra.group(1));
				tone.play(tones);
			}
		}
	}

	// "quiet " or none
	private static double level(String quiet) {
		return (quiet != null ? PlayerTones.QUIET : PlayerTones.LEVEL);
	}

	/** A tone being made: where it starts, how long it is held, its pitch moment by moment, and how it repeats. */
	static final class Tone {

		final int rate;
		long start;
		int count;
		DoubleUnaryOperator cents;
		double level = PlayerTones.LEVEL;
		// repeated every so many seconds, at these pitches in turn (none: played once)
		double every;
		double[] turns;

		Tone(long start, int count, double cents, int rate) {
			this.rate = rate;
			this.start = start;
			this.count = count;
			this.cents = seconds -> cents;
		}

		// the milliseconds in samples
		int samples(String ms) {
			return (int) Math.round(Double.parseDouble(ms) * this.rate / 1000);
		}

		// half of how long it is held, in seconds
		double half() {
			return this.count / 2.0 / this.rate;
		}

		// held for no time: not played
		void leaveOut() {
			this.count = 0;
		}

		void play(PlayerTones tones) {
			if (this.turns == null) {
				tones.add(new PlayerTones.Tone(this.start, this.count, this.cents, this.rate, this.level));
			} else {
				this.playInTurn(tones);
			}
		}

		private void playInTurn(PlayerTones tones) {
			int each = (int) Math.round(this.every * this.rate);
			for (int turn = 0; turn * each < this.count; turn++) {
				double cents = this.turns[turn % this.turns.length];
				tones.add(new PlayerTones.Tone(this.start + turn * each, (int) Math.round((this.every - APART) * this.rate), seconds -> cents, this.rate, this.level));
			}
		}
	}

	/** The changes "with <name>'s note ..." makes, joined by " and ". */
	static final class Changes {

		private interface Change {
			void apply(Matcher matcher, Tone tone, TGTrack track, TGExpectedNote note, double sixteenth);
		}

		private static final Map<Pattern, Change> CHANGES = new LinkedHashMap<Pattern, Change>();

		static {
			CHANGES.put(Pattern.compile("as written"), (m, tone, track, note, sixteenth) -> { });
			CHANGES.put(Pattern.compile("left out"), (m, tone, track, note, sixteenth) -> tone.leaveOut());
			CHANGES.put(Pattern.compile("quiet"), (m, tone, track, note, sixteenth) -> tone.level = PlayerTones.QUIET);
			CHANGES.put(Pattern.compile("(\\d+) ms (late|early)"), (m, tone, track, note, sixteenth) -> tone.start += tone.samples(m.group(1)) * (m.group(2).equals("late") ? 1 : -1));
			CHANGES.put(Pattern.compile("held for (\\d+) ms"), (m, tone, track, note, sixteenth) -> tone.count = tone.samples(m.group(1)));
			CHANGES.put(Pattern.compile("at fret (\\d+)"), (m, tone, track, note, sixteenth) -> tone.cents = constant(100.0 * fretKey(track, note, Integer.parseInt(m.group(1)))));
			CHANGES.put(Pattern.compile("(\\d+) cents (sharp|flat)"), (m, tone, track, note, sixteenth) -> tone.cents = shifted(tone.cents, Double.parseDouble(m.group(1)) * (m.group(2).equals("sharp") ? 1 : -1)));
			CHANGES.put(Pattern.compile("as ([A-G]#?\\d)(?: only)?"), (m, tone, track, note, sixteenth) -> tone.cents = constant(cents(m.group(1))));
			CHANGES.put(Pattern.compile("bent up (\\d+) semitones? over its first half"), (m, tone, track, note, sixteenth) -> tone.cents = bent(tone, Double.parseDouble(m.group(1)) * 100));
			CHANGES.put(Pattern.compile("gliding up to fret (\\d+) over its last half"), (m, tone, track, note, sixteenth) -> tone.cents = gliding(tone, 100.0 * fretKey(track, note, Integer.parseInt(m.group(1)))));
			CHANGES.put(Pattern.compile("with a vibrato of (\\d+) cents either way"), (m, tone, track, note, sixteenth) -> tone.cents = vibrato(tone.cents, Double.parseDouble(m.group(1))));
			CHANGES.put(Pattern.compile("as ([A-G]#?\\d)(?: and ([A-G]#?\\d) in turn,)? in sixteenths"), (m, tone, track, note, sixteenth) -> {
				tone.every = sixteenth;
				tone.turns = (m.group(2) == null ? new double[] {cents(m.group(1))} : new double[] {cents(m.group(1)), cents(m.group(2))});
			});
			CHANGES.put(Pattern.compile("as a (\\d+) Hz tone for (\\d+) ms"), (m, tone, track, note, sixteenth) -> {
				tone.cents = constant(6900 + 1200 * Math.log(Double.parseDouble(m.group(1)) / 440) / Math.log(2));
				tone.count = tone.samples(m.group(2));
			});
		}

		static void apply(String text, Tone tone, TGTrack track, TGExpectedNote note, double sixteenth) {
			for (String one : text.split(" and (?=held for|\\d+ ms|at fret|\\d+ cents|quiet|with a vibrato)")) {
				applyOne(one, tone, track, note, sixteenth);
			}
		}

		private static void applyOne(String one, Tone tone, TGTrack track, TGExpectedNote note, double sixteenth) {
			Map.Entry<Pattern, Change> change = CHANGES.entrySet().stream().filter(entry -> entry.getKey().matcher(one).matches()).findFirst()
				.orElseThrow(() -> new IllegalArgumentException(one));
			change.getValue().apply(matching(change.getKey(), one), tone, track, note, sixteenth);
		}

		private static DoubleUnaryOperator constant(double cents) {
			return seconds -> cents;
		}

		private static DoubleUnaryOperator shifted(DoubleUnaryOperator cents, double by) {
			return seconds -> cents.applyAsDouble(seconds) + by;
		}

		// up by the cents over its first half, in a straight line, then held there
		private static DoubleUnaryOperator bent(Tone tone, double by) {
			DoubleUnaryOperator cents = tone.cents;
			double half = tone.half();
			return seconds -> cents.applyAsDouble(seconds) + by * Math.min(1, seconds / half);
		}

		// held, then over its last half in a straight line to the pitch
		private static DoubleUnaryOperator gliding(Tone tone, double to) {
			DoubleUnaryOperator cents = tone.cents;
			double half = tone.half();
			return seconds -> {
				double from = cents.applyAsDouble(seconds);
				return from + (to - from) * Math.max(0, Math.min(1, (seconds - half) / half));
			};
		}

		// five times a second, the cents either way
		private static DoubleUnaryOperator vibrato(DoubleUnaryOperator cents, double by) {
			return seconds -> cents.applyAsDouble(seconds) + by * Math.sin(2 * Math.PI * 5 * seconds);
		}

		// the key of the fret on the note's string: the string's tuning, the fret and the track's transposition
		private static int fretKey(TGTrack track, TGExpectedNote note, int fret) {
			return track.getOffset() + fret + track.getStrings().get(note.getNote().getString() - 1).getValue();
		}
	}

	// a note's name in cents: "A4" 6900
	static double cents(String name) {
		Matcher matcher = NOTE_NAME.matcher(name);
		matcher.matches();
		int key = java.util.Arrays.asList(NAMES).indexOf(matcher.group(1)) + 12 * (Integer.parseInt(matcher.group(2)) + 1);
		return key * 100.0;
	}
}
