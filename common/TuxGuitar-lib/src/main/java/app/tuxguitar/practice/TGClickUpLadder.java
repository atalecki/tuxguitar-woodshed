package app.tuxguitar.practice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;

/**
 * Interleaved click-up of a song as it was started: its settings checked once, and its steps, in order. The sections
 * come into play one at a time; with N in play, step i (from 0) plays at rung i of the tempo ladder the run of sections
 * P_N[i mod length], where P_1 = 1, P_2 = 1-2, 2, and P_N = 1-N, N, (N-1)-N, N, ..., 2-N, N: the newest alone every
 * other step, between runs that reach back one section further each time. When the rungs run out before the steps with
 * N in play have ended on all N, they go on at the goal until they have (the ladder's tail). Adapting to the scores
 * of the passes it records, it decides which try of which step follows a try (after): a try made goes on up the
 * ladder, one missed plays the step again, so many misses in a row a rung slower, and a slower try made goes back up.
 */
public final class TGClickUpLadder {

	private final List<TGClickUpStep> steps;
	private final int passes;
	private final boolean countInEachStep;
	private final boolean countInEveryPass;
	private final int writtenBpm;
	private final int[] rungs;
	private final TGTempoMode tempoMode;
	private final boolean adapting;
	private final int bar;
	private final int misses;

	private TGClickUpLadder(List<TGClickUpStep> steps, int[] rungs, TGClickUpSettings settings, int writtenBpm) {
		this.steps = Collections.unmodifiableList(steps);
		this.rungs = rungs;
		this.writtenBpm = writtenBpm;
		this.tempoMode = settings.getTempoMode();
		this.adapting = settings.isAdapting();
		this.bar = settings.getBar();
		this.misses = settings.getMisses();
		this.passes = settings.getPasses();
		this.countInEachStep = settings.isCountInEachStep();
		this.countInEveryPass = settings.isCountInEachStep() && settings.isCountInEveryPass();
	}

	// the click-up as set, or the reason it cannot be played
	public static TGClickUpLadder of(TGClickUpSettings settings, TGSong song) throws TGPracticeRefusal {
		TGPracticeGrouping grouping = TGPracticeGrouping.of(settings.getMeasuresPerLine(), settings.getLinesPerPage());
		List<TGPracticeUnit> sections = grouping.units(settings.getUnit(), settings.getPassageFrom(), settings.getPassageTo(), song, "transport.click-up.refusal.passage");
		int[] rungs = rungs(settings.getTempoMode(), settings.getStart(), settings.getGoal(), settings.getIncrement());
		if (settings.getPasses() < 1) {
			throw new TGPracticeRefusal("transport.click-up.refusal.passes");
		}
		if (settings.isAdapting()) {
			checkAdapting(settings);
		}
		int writtenBpm = song.getMeasureHeader(sections.get(0).getFirst() - 1).getTempo().getQuarterValue();
		return new TGClickUpLadder(steps(sections, rungs, settings.getTempoMode(), writtenBpm), rungs, settings, writtenBpm);
	}

	// adapting: the reason its score to go on or its misses before a slower try lie outside their bounds
	private static void checkAdapting(TGClickUpSettings settings) throws TGPracticeRefusal {
		if (settings.getBar() < TGClickUpSettings.MIN_BAR || settings.getBar() > TGClickUpSettings.MAX_BAR) {
			throw new TGPracticeRefusal("transport.click-up.refusal.bar", String.valueOf(TGClickUpSettings.MIN_BAR), String.valueOf(TGClickUpSettings.MAX_BAR));
		}
		if (settings.getMisses() < TGClickUpSettings.MIN_MISSES || settings.getMisses() > TGClickUpSettings.MAX_MISSES) {
			throw new TGPracticeRefusal("transport.click-up.refusal.misses", String.valueOf(TGClickUpSettings.MIN_MISSES), String.valueOf(TGClickUpSettings.MAX_MISSES));
		}
	}

	// the steps, the sections coming into play one at a time, the tail of each at the goal, the last rung
	private static List<TGClickUpStep> steps(List<TGPracticeUnit> sections, int[] rungs, TGTempoMode mode, int writtenBpm) {
		List<TGClickUpStep> steps = new ArrayList<TGClickUpStep>();
		for (int inPlay = 1; inPlay <= sections.size(); inPlay++) {
			for (int i = 0; i < rungs.length || first(inPlay, i - 1) != 1; i++) {
				int rung = rungs[Math.min(i, rungs.length - 1)];
				int first = first(inPlay, i);
				steps.add(new TGClickUpStep(steps.size() + 1, sections.get(first - 1), sections.get(inPlay - 1), first, inPlay, rung, mode, mode.scale(rung, writtenBpm)));
			}
		}
		return steps;
	}

	// the first section of the run step i (from 0) plays with so many sections in play: P_N[i mod length]
	private static int first(int inPlay, int i) {
		int j = i % Math.max(1, 2 * (inPlay - 1));
		if (j % 2 == 1) {
			return inPlay;
		}
		return (j == 0 ? 1 : inPlay - j / 2);
	}

	// the ladder's rungs: start, start + increment, ... not past the goal, and the goal itself where the increment does
	// not land on it; or the reason it cannot be climbed
	private static int[] rungs(TGTempoMode mode, int start, int goal, int increment) throws TGPracticeRefusal {
		if (start < 1) {
			throw new TGPracticeRefusal("transport.click-up.refusal.start", TGPracticeWording.tempo(mode, 1, TGPracticeWording.APP));
		}
		if (goal < start) {
			throw new TGPracticeRefusal("transport.click-up.refusal.goal");
		}
		if (increment < 1) {
			throw new TGPracticeRefusal("transport.click-up.refusal.increment", TGPracticeWording.tempo(mode, 1, TGPracticeWording.APP));
		}
		int climbs = (goal - start) / increment;
		int[] rungs = new int[climbs + ((goal - start) % increment == 0 ? 1 : 2)];
		for (int k = 0; k <= climbs; k++) {
			rungs[k] = start + k * increment;
		}
		rungs[rungs.length - 1] = goal;
		return rungs;
	}

	// a play of it: its steps, one turn each, in order, from the first (each play its own course), each step's Count In
	// as many clicks as the function says before its first measure (the player's Count In's, whether it is on or not)
	public TGPracticeCourse course(ToIntFunction<TGMeasureHeader> clicks) {
		return new TGClickUpWrittenCourse(this, clicks);
	}

	// a play of it recording the armed tracks, so many (0: none): adapting, the course its scores decide (see
	// TGPracticeAdapting), refused with none armed; not adapting, its steps as written, as above
	public TGPracticeCourse course(ToIntFunction<TGMeasureHeader> clicks, int recording) throws TGPracticeRefusal {
		if (!this.adapting) {
			return this.course(clicks);
		}
		if (recording < 1) {
			throw new TGPracticeRefusal("transport.click-up.refusal.adapt-unarmed");
		}
		return new TGClickUpAdaptiveCourse(this, clicks, recording);
	}

	// the try after the one given, decided on whether it made the score to go on: made, the next step's first try (none
	// after the last step), or, made slower, the step again at its own rung; missed, the step again at the same rung, or,
	// after the misses before a slower try in a row there, one rung lower, never below the first
	Optional<TGClickUpTry> after(TGClickUpTry tried, boolean made) {
		if (made) {
			return this.made(tried);
		}
		int misses = tried.getMisses() + 1;
		if (misses < this.misses) {
			return Optional.of(this.again(tried, tried.getDown(), misses));
		}
		return Optional.of(this.again(tried, Math.min(tried.getDown() + 1, this.rungOf(tried.getStep())), 0));
	}

	private Optional<TGClickUpTry> made(TGClickUpTry tried) {
		if (tried.isSlower()) {
			return Optional.of(this.again(tried, 0, 0));
		}
		int next = tried.getStep().getNumber();
		return (next < this.steps.size() ? Optional.of(new TGClickUpTry(this.steps.get(next))) : Optional.empty());
	}

	// the try after the one given at its step, so many rungs below the step's own, after so many misses in a row there
	private TGClickUpTry again(TGClickUpTry tried, int down, int misses) {
		int rung = this.rungs[this.rungOf(tried.getStep()) - down];
		return new TGClickUpTry(tried.getStep(), tried.getAttempt() + 1, down, misses, rung, this.tempoMode.scale(rung, this.writtenBpm));
	}

	// the step's own rung, from 0
	private int rungOf(TGClickUpStep step) {
		return Arrays.binarySearch(this.rungs, step.getRung());
	}

	// the written bpm of the passage's first measure, which a ladder in bpm is read against
	public int getWrittenBpm() {
		return this.writtenBpm;
	}

	public List<TGClickUpStep> getSteps() {
		return this.steps;
	}

	// how many times each step plays its sections
	public int getPasses() {
		return this.passes;
	}

	// whether each step has a Count In, whether or not the player's Count In is on
	public boolean isCountInEachStep() {
		return this.countInEachStep;
	}

	// whether a Count In comes before every pass of a step, or only its first (or none: without one each step)
	public boolean isCountInEveryPass() {
		return this.countInEveryPass;
	}

	// whether it adapts to the scores of the passes it records
	public boolean isAdapting() {
		return this.adapting;
	}

	// the score to go on: what a pass needs, rounded, to make it
	public int getBar() {
		return this.bar;
	}

	// the misses before a slower try
	public int getMisses() {
		return this.misses;
	}
}
