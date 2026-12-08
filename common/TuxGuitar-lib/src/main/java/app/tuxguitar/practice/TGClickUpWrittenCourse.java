package app.tuxguitar.practice;

import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGMeasureHeader;

/**
 * Interleaved click-up's steps as written (TGClickUpLadder.course, not adapting): each step's first try, in order,
 * walked with a cursor; the last step is the last turn. Its turns are its steps, numbered alike: Repeat step and Previous
 * step move the cursor back to the step chosen, whose turn is its number.
 */
final class TGClickUpWrittenCourse extends TGClickUpCourse {

	// the step the next turn plays (from 0)
	private int cursor;

	TGClickUpWrittenCourse(TGClickUpLadder ladder, ToIntFunction<TGMeasureHeader> clicks) {
		super(ladder, clicks);
	}

	public TGPracticePlan ahead() {
		List<TGClickUpStep> steps = this.ladder.getSteps();
		TGClickUpStep step = steps.get(this.cursor++);
		return this.plan(new TGClickUpTry(step), this.cursor == steps.size());
	}

	public Optional<TGPracticeAdapting> getAdapting() {
		return Optional.empty();
	}

	public int repeat(int turn) {
		return this.planNext(turn);
	}

	public int previous(int turn) {
		return this.planNext(Math.max(1, turn - 1));
	}

	// the step (from 1) is planned next; its turn is its number
	private int planNext(int step) {
		this.cursor = step - 1;
		return step;
	}
}
