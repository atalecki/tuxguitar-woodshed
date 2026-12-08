package app.tuxguitar.audio.action;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGPractised;
import app.tuxguitar.audio.TGRender;
import app.tuxguitar.audio.TGSessionRecording;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.TGTurn;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Plays an interleaved practice session offline, as TGPlayAction plays the song: its turns, chosen from a seed, back to
 * back, each its own Count In (with Count In before each turn on, as long as the player's Count In, which need not be
 * on, in its first measure's time signature and tempo) then its unit's
 * measures once each in score order (TGSongTime.unit), each at the session's own tempo read against its first measure
 * (in percent of the written tempo, or in bpm); Play looped, the Loop Range, the Percentage of Tempo and Training Mode
 * take no part and stay as they were. The session's schedule plans each turn as it is chosen: with the interval clock a turn loops its unit for
 * its passes and a break comes before the next (TGTurn.planned), and the schedule says which turn is the last. Given
 * interleaved click-up instead (ATTRIBUTE_CLICK_UP), it plays its steps the same way, each at its own tempo scale, each
 * its own Count In (with Count In before each step on, as long as the player's Count In, which need not be on), and the
 * Percentage of Tempo takes no part either. It stops by itself after the last turn, or at ATTRIBUTE_STOP_SAMPLE;
 * either way the session has ended, and the measures its turns played to their end are practice: TuxGuitar's practice
 * journal is told them (TGPractised.session).
 *
 * With a track armed when it starts, the session records (README, Session takes): refused, saying why, without a note
 * detector (TGSessionRecording.refusal) or a tab track; else TuxGuitar asks once which tab track to score against
 * (declined: nothing plays). It plays as recording does, then records each whole pass on the armed tracks into the
 * session's takes, scores each, and once all are scored keeps the best of each section in the song, one undo step
 * (TGSessionRecording).
 */
public class TGPractiseAction extends TGPlayAction {

	public static final String NAME = "action.audio.practise";

	public static final String ATTRIBUTE_SESSION = "practice session";
	// the seed of the random choice of the turns
	public static final String ATTRIBUTE_SEED = "seed";
	// interleaved click-up as started (TGClickUpLadder), played instead of a session
	public static final String ATTRIBUTE_CLICK_UP = "click-up";

	// what this play plays, made as it starts
	private static final String ATTRIBUTE_COURSE = "practice course";
	// whether this play records (a track armed as it starts)
	private static final String ATTRIBUTE_RECORDING = "practice recording";

	public TGPractiseAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		TGPracticeCourse course = course(getContext(), context);
		List<TGTrack> armed = TGAudioSession.getInstance(getContext()).getArmedTracks(song);
		context.setAttribute(ATTRIBUTE_COURSE, course);
		context.setAttribute(ATTRIBUTE_RECORDING, !armed.isEmpty());
		if (armed.isEmpty()) {
			this.practise(context, course, song);
		} else {
			this.record(context, course, song, armed);
		}
	}

	// plays the course, which has ended then; the measures its turns played to their end are practice
	private void practise(TGActionContext context, TGPracticeCourse course, TGSong song) {
		super.processAction(context);
		course.end();
		TGPractised.session(context.<TGRender>getAttribute(ATTRIBUTE_RENDER).getTimeline(), TGPracticeJournal.getInstance(getContext()).sink(song));
	}

	// refused without a note detector or a tab track; else played, recorded and scored against the tab track I choose
	// (declining plays nothing)
	private void record(TGActionContext context, TGPracticeCourse course, TGSong song, List<TGTrack> armed) {
		TGTakeScoring scoring = TGTakeScoring.getInstance(getContext());
		String refusal = TGSessionRecording.refusal(scoring, course.getModeName());
		if (refusal != null) {
			throw new TGActionException(refusal);
		}
		try {
			scoring.chooseTabTrack(song, tab -> this.record(context, course, song, armed, new TGSessionRecording(getContext(), getSongManager(context), song, tab)));
		} catch (TGScoringRefusal refused) {
			throw new TGActionException(refused.getMessage());
		}
	}

	// played as recording plays, then its passes recorded and scored, and the best kept once scored
	private void record(TGActionContext context, TGPracticeCourse course, TGSong song, List<TGTrack> armed, TGSessionRecording recording) {
		recording.follows(course);
		this.practise(context, course, song);
		TGRender render = context.getAttribute(ATTRIBUTE_RENDER);
		recording.record(TGAudioSession.getInstance(getContext()), armed, render.getTimeline(), render.getLatency());
		recording.end();
	}

	// a session that records plays as recording does
	protected boolean recording(TGActionContext context) {
		return Boolean.TRUE.equals(context.getAttribute(ATTRIBUTE_RECORDING));
	}

	// the click-up's course, if one is given; else the session's
	private static TGPracticeCourse course(TGContext context, TGActionContext actionContext) {
		TGClickUpLadder clickUp = actionContext.getAttribute(ATTRIBUTE_CLICK_UP);
		if (clickUp != null) {
			return course(context, clickUp);
		}
		return course(context, actionContext.getAttribute(ATTRIBUTE_SESSION), actionContext.getAttribute(ATTRIBUTE_SEED));
	}

	// the session's course, with the turns the seed chooses, each turn's Count In as long as the player's Count In, on or
	// off, at the session's tempo
	private static TGPracticeCourse course(TGContext context, TGPracticeSession session, long seed) {
		return session.course(seed, MidiPlayer.getInstance(context).getCountDown()::clicks);
	}

	// the click-up's course, each step's Count In as long as the player's Count In, on or off
	private static TGPracticeCourse course(TGContext context, TGClickUpLadder clickUp) {
		return clickUp.course(MidiPlayer.getInstance(context).getCountDown()::clicks);
	}

	protected TGTimeline timeline(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		return timeline(getContext(), song, context.<TGPracticeCourse>getAttribute(ATTRIBUTE_COURSE));
	}

	// the song as written: the units' measures are where it plays them (see TGSongTime.unit)
	protected MidiPlayerMode mode() {
		return new MidiPlayerMode();
	}

	// what the session plays, with the turns the seed chooses, with Count In as it is now, at the session's tempo
	public static TGTimeline timeline(TGContext context, TGSong song, TGPracticeSession session, long seed) {
		return timeline(context, song, course(context, session, seed));
	}

	// what the click-up plays, its steps one after the other, each Count In as long as the player's Count In is now
	public static TGTimeline timeline(TGContext context, TGSong song, TGClickUpLadder clickUp) {
		return timeline(context, song, course(context, clickUp));
	}

	// what the course plays, each turn planned as it starts, up to its last, each Count In as the course says
	private static TGTimeline timeline(TGContext context, TGSong song, TGPracticeCourse course) {
		int sampleRate = TGAudioSession.getInstance(context).getDevice().getSampleRate();
		List<TGTurn> turns = new ArrayList<TGTurn>();
		long rest = 0;
		TGPracticePlan plan;
		do {
			plan = course.next();
			turns.addAll(TGTurn.planned(song, plan, turns.size(), rest, course::clicks, sampleRate));
			rest = plan.getBreakSeconds() * (long) sampleRate;
		} while (!plan.isLast());
		return TGTimeline.of(song, turns, sampleRate);
	}
}
