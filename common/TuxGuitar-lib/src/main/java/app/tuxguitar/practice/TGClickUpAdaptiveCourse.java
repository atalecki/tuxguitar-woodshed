package app.tuxguitar.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGMeasureHeader;

/**
 * Interleaved click-up adapting to my scores (TGClickUpLadder.course of a play recording the armed tracks): a turn per
 * try, each decided on the results of the try before (TGPracticeAdapting), which the ladder's tries turn into the
 * next try (TGClickUpTries.after). The first try, the first step's, is decided at once. A try makes it when every pass of it,
 * on every track recorded, makes the score to go on or has nothing to score; one pass below it is a miss, decided at
 * once. No turn is the last as planned: it is decided that none follows once the last step is made. Repeat step and
 * Previous step plan the first try of the step chosen (the step of the turn's try, or the one before it) next, in place
 * of the turn they are chosen during, its misses from 0. Planned on the player's thread, told results where the song is
 * edited: each change of its state holds its lock.
 */
final class TGClickUpAdaptiveCourse extends TGClickUpCourse implements TGPracticeAdapting {

	private final TGClickUpTries tries;
	// the results a try is made on: a pass's on each track recorded
	private final int results;
	// the tries planned, by turn (turn 1 first)
	private final List<TGClickUpTry> planned = new ArrayList<TGClickUpTry>();
	// the plan of the turn planned last, whose results decide the next; null before the first and once replaced
	private TGPracticePlan plan;
	// the results of that turn's passes that made it, so far
	private int made;
	// whether the try after it is decided, and which (null: none follows)
	private boolean decided;
	private TGClickUpTry next;

	TGClickUpAdaptiveCourse(TGClickUpLadder ladder, ToIntFunction<TGMeasureHeader> clicks, int recording) {
		super(ladder, clicks);
		this.tries = ladder.tries();
		this.results = ladder.getPasses() * recording;
		this.decide(Optional.of(this.tries.first(1)));
	}

	private void decide(Optional<TGClickUpTry> next) {
		this.decided = true;
		this.next = next.orElse(null);
	}

	// the try decided; none is before its turn's results are in, nor once the ladder is climbed
	public synchronized TGPracticePlan ahead() {
		if (this.next == null) {
			throw new IllegalStateException("No try of interleaved click-up is decided");
		}
		this.planned.add(this.next);
		this.plan = this.plan(this.next, false);
		this.made = 0;
		this.decided = false;
		this.next = null;
		return this.plan;
	}

	public Optional<TGPracticeAdapting> getAdapting() {
		return Optional.of(this);
	}

	public synchronized void scored(TGPassScore score) {
		this.result(score.getPlan(), score.getScore() >= this.ladder.getBar());
	}

	public synchronized void unscored(TGPracticePlan plan) {
		this.result(plan, true);
	}

	// undecided, no pass of it missed: the results not told make it
	public synchronized void overdue(TGPracticePlan plan) {
		if (plan == this.plan && !this.decided) {
			this.decide(this.tries.after(this.tried(), true));
		}
	}

	// a result of a pass of the plan's turn: looked at only while the turn planned last waits on its results
	private void result(TGPracticePlan of, boolean made) {
		if (of != this.plan || this.decided) {
			return;
		}
		if (!made) {
			this.decide(this.tries.after(this.tried(), false));
			return;
		}
		this.made++;
		if (this.made == this.results) {
			this.decide(this.tries.after(this.tried(), true));
		}
	}

	// the try planned last
	private TGClickUpTry tried() {
		return this.planned.get(this.planned.size() - 1);
	}

	public synchronized boolean isDecided() {
		return this.decided;
	}

	public synchronized boolean isClimbed() {
		return (this.decided && this.next == null);
	}

	public synchronized int repeat(int turn) {
		return this.replay(turn, this.planned.get(turn - 1).getStep().getNumber());
	}

	public synchronized int previous(int turn) {
		return this.replay(turn, Math.max(1, this.planned.get(turn - 1).getStep().getNumber() - 1));
	}

	// the first try of the step (from 1) is planned next, as the turn given: the turns planned from it on are dropped
	private int replay(int turn, int step) {
		this.planned.subList(turn - 1, this.planned.size()).clear();
		this.plan = null;
		this.decide(Optional.of(this.tries.first(step)));
		return turn;
	}
}
