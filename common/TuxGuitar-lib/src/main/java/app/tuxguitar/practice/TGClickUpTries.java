package app.tuxguitar.practice;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Which try of interleaved click-up follows a try, adapting to the scores (README, Adapt to my scores): the ladder's
 * steps and rungs, the written bpm a ladder in bpm is read against, and the misses before a slower try. A try made goes
 * on up the ladder (a slower try made, back up to its step's own rung); one missed plays its step again, and after the
 * misses before a slower try in a row, one rung lower, never below the first. Immutable.
 */
final class TGClickUpTries {

	private final List<TGClickUpStep> steps;
	private final int[] rungs;
	private final int writtenBpm;
	private final int misses;

	TGClickUpTries(List<TGClickUpStep> steps, int[] rungs, int writtenBpm, int misses) {
		this.steps = steps;
		this.rungs = rungs;
		this.writtenBpm = writtenBpm;
		this.misses = misses;
	}

	// the first try of the step (from 1), at its own rung
	TGClickUpTry first(int step) {
		return new TGClickUpTry(this.steps.get(step - 1));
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
		return (next < this.steps.size() ? Optional.of(this.first(next + 1)) : Optional.empty());
	}

	// the try after the one given at its step, so many rungs below the step's own, after so many misses in a row there
	private TGClickUpTry again(TGClickUpTry tried, int down, int misses) {
		TGClickUpStep step = tried.getStep();
		int rung = this.rungs[this.rungOf(step) - down];
		return new TGClickUpTry(step, tried.getAttempt() + 1, down, misses, rung, step.getTempoMode().scale(rung, this.writtenBpm));
	}

	// the step's own rung, from 0
	private int rungOf(TGClickUpStep step) {
		return Arrays.binarySearch(this.rungs, step.getRung());
	}
}
