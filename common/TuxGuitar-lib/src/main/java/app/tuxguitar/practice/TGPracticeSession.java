package app.tuxguitar.practice;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

import app.tuxguitar.practice.history.TGPracticeBand;
import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;

/**
 * Interleaved practice of a song as it was started: its settings checked once, its pool (the blocks it chooses from, in
 * order, TGPracticeBlock), its number of turns and plays per turn (or its interval clock, which times it), its rules and whether each turn has a Count In
 * (its own, whether or not the player's Count In is on) and every pass of it one, its tempo (its own, whatever the player's Percentage of Tempo);
 * under way until it ends. The blocks' weights are read from the song's
 * difficulty flags when asked, so a flag set during the session counts; a measure without a flag above 1x weighs by its
 * scores, its automatic weight: the band (TGPracticeBand) of the average of its last scores, as its practice history
 * stood when the session started (weights: the one place a measure's weight is decided, for the chooser and for the
 * weight rule's refusals alike). Before it starts, the form's field of units per
 * block is bounded by blockLimit, which start accepts and one more it refuses (the flags aside).
 */
public final class TGPracticeSession {

	private final TGSong song;
	private final List<TGPracticeBlock> pool;
	private final int turns;
	private final TGPracticeClock clock;
	private final boolean noConsecutiveRepeats;
	private final boolean completeCycle;
	private final boolean countInEachTurn;
	private final boolean countInEveryPass;
	private final int plays;
	private final TGTempoMode tempoMode;
	private final int tempo;
	// each measure's automatic weight, by measure of the song (from 0)
	private final int[] automatic;
	// whether it has ended: set once, on the thread that ends it (the player's or the app's), read on any
	private volatile boolean ended;

	private TGPracticeSession(TGSong song, List<TGPracticeBlock> pool, TGPracticeSettings settings, TGPracticeClock clock, int[] automatic) {
		this.song = song;
		this.automatic = automatic;
		this.pool = Collections.unmodifiableList(pool);
		this.clock = clock;
		this.turns = (clock != null ? clock.mostTurns() : settings.getTurns());
		// with the clock, a pool of one block plays it every turn
		this.noConsecutiveRepeats = settings.isNoConsecutiveRepeats() && !(clock != null && pool.size() == 1);
		this.completeCycle = settings.isCompleteCycle();
		this.countInEachTurn = settings.isCountInEachTurn();
		this.countInEveryPass = settings.isCountInBeforeEveryPass();
		this.plays = settings.getPlaysPerTurn();
		this.tempoMode = settings.getTempoMode();
		this.tempo = settings.getTempo();
	}

	// the session as set, of a song without scores, or the reason it cannot be played
	public static TGPracticeSession start(TGPracticeSettings settings, TGSong song) throws TGPracticeRefusal {
		return start(settings, song, TGScoreAverages.NONE);
	}

	// the session as set, or the reason it cannot be played; the scores are the averages of each measure's last scores,
	// as the song's practice history gives them now (TGPracticeHistory.averages)
	public static TGPracticeSession start(TGPracticeSettings settings, TGSong song, TGScoreAverages scores) throws TGPracticeRefusal {
		TGPracticeGrouping grouping = TGPracticeGrouping.of(settings.getMeasuresPerLine(), settings.getLinesPerPage());
		checkTempo(settings);
		List<TGPracticeBlock> pool = pool(grouping, settings, song);
		TGPracticeClock clock = clock(settings);
		TGPracticeSession session = new TGPracticeSession(song, pool, settings, clock, automatic(settings, song, scores));
		session.check(session.weights(), session.turns);
		return session;
	}

	// each measure's automatic weight, by measure of the song (from 0): the band of the average of its last scores, as
	// many as set; 1 for a measure without scores, and for every measure while scores do not weigh. Refuses a number
	// of scores averaged outside 1 to 10 (while scores weigh)
	private static int[] automatic(TGPracticeSettings settings, TGSong song, TGScoreAverages scores) throws TGPracticeRefusal {
		int[] weights = new int[song.countMeasureHeaders()];
		Arrays.fill(weights, TGPracticeBand.STRONGEST);
		if (settings.isScoresWeigh()) {
			int averaged = settings.getScoresAveraged();
			if (averaged < TGPracticeSettings.MIN_SCORES_AVERAGED || averaged > TGPracticeSettings.MAX_SCORES_AVERAGED) {
				throw new TGPracticeRefusal("transport.practice.refusal.scores-averaged", String.valueOf(TGPracticeSettings.MIN_SCORES_AVERAGED),
					String.valueOf(TGPracticeSettings.MAX_SCORES_AVERAGED));
			}
			Arrays.setAll(weights, index -> band(scores.of(index + 1, averaged)));
		}
		return weights;
	}

	// the band of the average; 1 for none
	private static int band(OptionalDouble average) {
		return (average.isPresent() ? TGPracticeBand.of(average.getAsDouble()) : TGPracticeBand.STRONGEST);
	}

	// the most units per block a form still being filled in lets a block hold: as many as its pool holds
	// (TGPracticeBlock refuses more), one fewer while "No consecutive repeats" would refuse a pool of one block; at least
	// 1, the fewest a block holds. Refusals that hang on the flags stay start's
	public static int blockLimit(TGPracticeSettings form, TGSong song) {
		return Math.max(1, TGPracticeGrouping.poolUnits(form, song) - (refusesOneBlock(form) ? 1 : 0));
	}

	// whether the form's "No consecutive repeats" refuses a pool of one block (TGPracticeRule): on, for more than 1 turn,
	// and the clock off (a timed pool of one block drops the rule)
	private static boolean refusesOneBlock(TGPracticeSettings form) {
		return (form.isNoConsecutiveRepeats() && !form.isIntervalClock() && form.getTurns() > 1);
	}

	// refuses a tempo below 1 (a tempo is above 0)
	private static void checkTempo(TGPracticeSettings settings) throws TGPracticeRefusal {
		if (settings.getTempo() < 1) {
			throw new TGPracticeRefusal("transport.practice.refusal.tempo", TGPracticeWording.tempo(settings.getTempoMode(), 1, TGPracticeWording.APP));
		}
	}

	// the interval clock as set (null: off, the number of turns set, at least 1, and the plays per turn, at least 1)
	private static TGPracticeClock clock(TGPracticeSettings settings) throws TGPracticeRefusal {
		if (settings.isIntervalClock()) {
			return TGPracticeClock.of(settings);
		}
		if (settings.getTurns() < 1) {
			throw new TGPracticeRefusal("transport.practice.refusal.turns");
		}
		if (settings.getPlaysPerTurn() < 1) {
			throw new TGPracticeRefusal("transport.practice.refusal.plays");
		}
		return null;
	}

	// the blocks of the pool's units, so many units each
	private static List<TGPracticeBlock> pool(TGPracticeGrouping grouping, TGPracticeSettings settings, TGSong song) throws TGPracticeRefusal {
		List<TGPracticeUnit> units = grouping.units(settings.getUnit(), settings.getPoolFrom(), settings.getPoolTo(), song, "transport.practice.refusal.pool");
		return TGPracticeBlock.blocks(units, settings.getUnitsPerBlock());
	}

	// refuses weights that cannot keep "No consecutive repeats" (when it is on) for that many turns
	void check(int[] weights, int turnCount) throws TGPracticeRefusal {
		if (this.noConsecutiveRepeats) {
			TGPracticeRule.check(this.pool, weights, turnCount, this.completeCycle);
		}
	}

	// the interval clock that times the session; none: it plays its number of turns
	public Optional<TGPracticeClock> getClock() {
		return Optional.ofNullable(this.clock);
	}

	public List<TGPracticeBlock> getPool() {
		return this.pool;
	}

	// the number of turns set; with the interval clock, the most turns the session can hold
	public int getTurns() {
		return this.turns;
	}

	// whether no block may come twice in a row: as set, but never for a timed pool of one block
	public boolean isNoConsecutiveRepeats() {
		return this.noConsecutiveRepeats;
	}

	public boolean isCompleteCycle() {
		return this.completeCycle;
	}

	// whether each turn has a Count In, whether or not the player's Count In is on
	public boolean isCountInEachTurn() {
		return this.countInEachTurn;
	}

	// whether a Count In comes before every pass of a turn, not its first only
	boolean isCountInEveryPass() {
		return this.countInEveryPass;
	}

	// without the interval clock, how many times a turn plays its block
	int getPlays() {
		return this.plays;
	}

	// each block's weight, by block of the pool, as the song's flags are now, over the measures' automatic weights
	public int[] weights() {
		return this.weights(TGPracticeUnit.difficulties(this.song));
	}

	// as weights(), the measure given (from 1) read as flagged that difficult
	int[] weights(int measure, int difficulty) {
		IntUnaryOperator flags = TGPracticeUnit.difficulties(this.song);
		return this.weights(number -> (number == measure ? difficulty : flags.applyAsInt(number)));
	}

	// each block's weight, the flags as given: a measure flagged above 1x weighs its flag, any other its automatic weight
	private int[] weights(IntUnaryOperator flags) {
		return TGPracticeBlock.weights(this.pool, number -> {
			int flag = flags.applyAsInt(number);
			return (flag > TGMeasureHeader.DIFFICULTY_NONE ? flag : this.automatic[number - 1]);
		});
	}

	// whether the session has ended: after its last turn, or as Stop, moving the position or an edit ends it
	public boolean isEnded() {
		return this.ended;
	}

	// ends the session; one that has ended stays ended
	public void end() {
		this.ended = true;
	}

	// chooses the session's turns, one by one, at random: the same seed, the same turns
	public TGPracticeChooser chooser(long seed) {
		return new TGPracticeChooser(this, seed);
	}

	// the tempo scale of a turn whose first measure is the header: the session's tempo, a bpm read against that measure's
	// written bpm
	TGTempoScale scaleOf(TGMeasureHeader first) {
		return this.tempoMode.scale(this.tempo, first.getTempo().getQuarterValue());
	}

	// the session's course: its turns chosen from the seed (chooser), each planned as it is chosen (schedule), each
	// turn's Count In as many clicks as the function says (the player's Count In's, whether it is on or not) with Count In
	// before each turn on, each turn at the session's tempo
	public TGPracticeCourse course(long seed, ToIntFunction<TGMeasureHeader> clicks) {
		return new TGPracticeRandomCourse(this.chooser(seed), this.schedule(clicks));
	}

	// plans the session's turns as they are chosen, its Count In clicks before a turn whose first measure is the header
	// as the function says with Count In before each turn on (0: none), each turn at the session's tempo
	public TGPracticeSchedule schedule(ToIntFunction<TGMeasureHeader> clicks) {
		return new TGPracticeSchedule(this, this.song, clicks);
	}
}
