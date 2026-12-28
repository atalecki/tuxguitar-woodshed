package app.tuxguitar.practice;

import java.util.Optional;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The practice session under way in a context: the course that began playing last, until it ends (TGPracticeCourse.end:
 * after its last turn, or as Stop, moving the position or an edit ends it). An edit made meanwhile asks it (see
 * editor-utils' TGPracticeEdits): the course checks a flag, mute, solo and markers keep it, and any other edit ends it.
 * A session that records tells it the score of each pass as it is scored, with its course: the app shows the last one
 * of the session begun last (none until it scores one; a late score of a session before it is not its own).
 */
public final class TGPracticeUnderWay {

	// set on the thread that starts playing, read on the one that edits
	private volatile TGPracticeCourse course;
	// set where the song is edited, read where the app shows it
	private volatile TGPassScore lastScore;

	private TGPracticeUnderWay() {
	}

	public static TGPracticeUnderWay getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGPracticeUnderWay.class.getName(), unused -> new TGPracticeUnderWay());
	}

	// the course is under way from now on
	public void begin(TGPracticeCourse course) {
		this.lastScore = null;
		this.course = course;
	}

	// the score of the pass of the course scored last: kept while that course is the one begun last (a pass of a
	// session before it, scored late, is not its own)
	public void setLastScore(TGPracticeCourse of, TGPassScore score) {
		if (of == this.course) {
			this.lastScore = score;
		}
	}

	// the score of the pass scored last in the session begun last; none before it scores one
	public Optional<TGPassScore> getLastScore() {
		return Optional.ofNullable(this.lastScore);
	}

	// the course under way; null when none is
	public TGPracticeCourse getCourse() {
		TGPracticeCourse playing = this.course;
		return (playing != null && !playing.isEnded() ? playing : null);
	}
}
