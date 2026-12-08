package app.tuxguitar.practice;

import java.util.Optional;

/**
 * A turn of an interleaved practice session as the app shows it: its number in the session (from 1) and the units its
 * plan plays, from one to another (their kind and numbers; the same unit, when it plays one), and the interleaved
 * click-up step it plays, if any (the try of it), and which of its plays (passes) sounds, of how many; without the
 * interval clock, the session's number of turns; with it (timed), whether it is the break before the turn, and the
 * seconds left to the turn's end or in the break, rounded up; or the gap after a click-up step whose course waits for
 * its scores (adapting to them). The app words it in its own language. Immutable.
 */
public final class TGPracticeTurn {

	// a timed session does not know its number of turns
	private static final int TIMED = 0;

	// what sounds: the turn, the break before it, or nothing while the course waits for its scores
	private enum Phase {
		TURN, BREAK, SCORING
	}

	private final int turn;
	private final int turns;
	private final TGPracticeUnit from;
	private final TGPracticeUnit to;
	private final Phase phase;
	private final int secondsLeft;
	private final Optional<TGClickUpTry> tried;
	private final int play;
	private final int plays;

	// a turn of a session of so many turns, as planned, its first play
	public TGPracticeTurn(int turn, int turns, TGPracticePlan plan) {
		this(turn, turns, plan, 1);
	}

	// a turn of a session of so many turns, as planned, during its play given (from 1)
	public TGPracticeTurn(int turn, int turns, TGPracticePlan plan, int play) {
		this(turn, turns, plan, Phase.TURN, 0, play);
	}

	private TGPracticeTurn(int turn, int turns, TGPracticePlan plan, Phase phase, int secondsLeft, int play) {
		this.turn = turn;
		this.turns = turns;
		this.from = plan.getFrom();
		this.to = plan.getTo();
		this.phase = phase;
		this.secondsLeft = secondsLeft;
		this.tried = plan.getTry();
		this.play = play;
		this.plays = plan.getPasses();
	}

	// a turn of a timed session, as planned, so many seconds before its end
	public static TGPracticeTurn timed(int turn, TGPracticePlan plan, int secondsLeft) {
		return new TGPracticeTurn(turn, TIMED, plan, Phase.TURN, secondsLeft, 1);
	}

	// the break before a turn of a timed session, as planned, so many seconds before its end
	public static TGPracticeTurn inBreak(int turn, TGPracticePlan plan, int secondsLeft) {
		return new TGPracticeTurn(turn, TIMED, plan, Phase.BREAK, secondsLeft, 1);
	}

	// the gap after a turn of a session of so many turns, as planned, while its course waits for the turn's scores
	public static TGPracticeTurn scoring(int turn, int turns, TGPracticePlan plan) {
		return new TGPracticeTurn(turn, turns, plan, Phase.SCORING, 0, plan.getPasses());
	}

	// which of its plays sounds, from 1
	public int getPlay() {
		return this.play;
	}

	// how many times the turn plays its units (with the interval clock, as many as its time takes)
	public int getPlays() {
		return this.plays;
	}

	public int getTurn() {
		return this.turn;
	}

	// the session's number of turns; 0 when it is timed
	public int getTurns() {
		return this.turns;
	}

	// the first unit it plays
	public TGPracticeUnit getFrom() {
		return this.from;
	}

	// the last unit it plays (the first, when it plays one)
	public TGPracticeUnit getTo() {
		return this.to;
	}

	// whether the interval clock times the session
	public boolean isTimed() {
		return this.turns == TIMED;
	}

	// whether it is the break before the turn (timed only)
	public boolean isBreak() {
		return this.phase == Phase.BREAK;
	}

	// whether it is the gap after the turn, its course waiting for its scores
	public boolean isScoring() {
		return this.phase == Phase.SCORING;
	}

	// the seconds left to the turn's end, or in the break before it, rounded up (timed only; else 0)
	public int getSecondsLeft() {
		return this.secondsLeft;
	}

	// the interleaved click-up step it plays (the app shows its tempo); none for interleaved practice's turns
	public Optional<TGClickUpStep> getStep() {
		return this.tried.map(TGClickUpTry::getStep);
	}

	// the try of the interleaved click-up step it plays (the app shows which, or its slower tempo); none for interleaved
	// practice's turns
	public Optional<TGClickUpTry> getTry() {
		return this.tried;
	}
}
