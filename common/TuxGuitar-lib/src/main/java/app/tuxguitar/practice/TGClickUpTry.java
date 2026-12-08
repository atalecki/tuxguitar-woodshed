package app.tuxguitar.practice;

/**
 * A try of an interleaved click-up step: one playing of the step's sections, its passes, at the step's own rung or, a
 * slower try, at a rung of the ladder so many below it (TGClickUpLadder.after decides which try follows which). Which
 * try at the step it is (from 1: a click-up that does not adapt plays each step once, its first try), the rung it plays
 * at, in the ladder's unit, and its tempo scale; and how many tries in a row before it missed at that tempo. Immutable.
 */
public final class TGClickUpTry {

	private final TGClickUpStep step;
	private final int attempt;
	// the rungs below the step's own it plays at (0: its own)
	private final int down;
	// the tries before it in a row at its tempo that missed
	private final int misses;
	private final int rung;
	private final TGTempoScale scale;

	// the step's first try, at its own rung
	TGClickUpTry(TGClickUpStep step) {
		this(step, 1, 0, 0, step.getRung(), step.getScale());
	}

	TGClickUpTry(TGClickUpStep step, int attempt, int down, int misses, int rung, TGTempoScale scale) {
		this.step = step;
		this.attempt = attempt;
		this.down = down;
		this.misses = misses;
		this.rung = rung;
		this.scale = scale;
	}

	// the step it tries, at the step's own rung
	public TGClickUpStep getStep() {
		return this.step;
	}

	// which try at the step it is, from 1
	public int getAttempt() {
		return this.attempt;
	}

	// whether it plays below the step's own rung
	public boolean isSlower() {
		return this.down > 0;
	}

	// the rung it plays at, in the ladder's unit
	public int getRung() {
		return this.rung;
	}

	public TGTempoScale getScale() {
		return this.scale;
	}

	int getDown() {
		return this.down;
	}

	int getMisses() {
		return this.misses;
	}

	// its step's reading, then " try 2" after the first try at the step's tempo, " slower at 50%" for a slower try:
	// "1-2@75% try 2", "2@75% slower at 50%"
	public String toString() {
		if (this.isSlower()) {
			return this.step + " slower at " + this.step.getTempoMode().reading(this.rung);
		}
		return this.step + (this.attempt > 1 ? " try " + this.attempt : "");
	}
}
