package app.tuxguitar.practice;

import java.util.Optional;
import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.util.TGMessagesManager;

/**
 * Interleaved click-up's course (TGClickUpLadder.course): a turn per try of a step of the ladder (TGClickUpTry), each
 * the measures of the step's sections at the try's tempo scale, the ladder's passes, with no break. Its steps as
 * written (TGClickUpWrittenCourse), each tried once, in order, or as its scores decide (TGClickUpAdaptiveCourse). A
 * step counts in with the click-up's Count In before each step on, whether or not the player's Count In is. It counts
 * the ladder's steps and is not timed. A flag changes none of them (it chooses nothing a flag could weigh), so it takes
 * any. Its turns are tries of its steps (getSteps): Repeat step and Previous step go back to one. One per play, planned
 * on the one thread that lays the turns, ended on any.
 */
abstract class TGClickUpCourse implements TGPracticeCourse, TGPracticeSteps {

	final TGClickUpLadder ladder;
	// the clicks of a Count In before the header's measure, the player's Count In on or off
	private final ToIntFunction<TGMeasureHeader> clicks;
	// whether it has ended: set once, on the thread that ends it, read on any
	private volatile boolean ended;

	TGClickUpCourse(TGClickUpLadder ladder, ToIntFunction<TGMeasureHeader> clicks) {
		this.ladder = ladder;
		this.clicks = clicks;
	}

	// the turn of the try: the ladder's passes and Count Ins, the session's last or not
	TGPracticePlan plan(TGClickUpTry tried, boolean last) {
		return new TGPracticePlan(tried, this.ladder.getPasses(), this.ladder.isCountInEveryPass(), last);
	}

	// the order of the tries does not hang on when one starts
	public void started() {
	}

	public TGPracticePlan next() {
		return this.ahead();
	}

	public int clicks(TGMeasureHeader first) {
		return (this.ladder.isCountInEachStep() ? this.clicks.applyAsInt(first) : 0);
	}

	public void checkFlag(int measure, int difficulty) {
	}

	public String getModeName() {
		return TGMessagesManager.getProperty("transport.click-up.mode");
	}

	public boolean isTimed() {
		return false;
	}

	public int getTurns() {
		return this.ladder.getSteps().size();
	}

	public boolean isEnded() {
		return this.ended;
	}

	public void end() {
		this.ended = true;
	}

	public Optional<TGPracticeSteps> getSteps() {
		return Optional.of(this);
	}
}
