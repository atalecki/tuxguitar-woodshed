package app.tuxguitar.audio.action;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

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
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeRefusal;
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
 *
 * Interleaved click-up adapting to my scores needs a track armed (refused, saying why, with none: TGClickUpLadder.course
 * of the tracks recorded); it plays as live does, each try decided on the scores of the one before: it is planned,
 * played up to the stop sample, recorded and scored, and the course decides the next, until the ladder is climbed, the
 * stop sample is reached, a try is still undecided once played (its scores left for later: the session ends there, as
 * Stop would), or MOST_TRIES tries have played. The plugin delay compensation its tries are recorded with is the first
 * try's; the timeline is rendered once more as a whole. What plays is told, each time a try joins it, to
 * ATTRIBUTE_ALONG, if given (a player playing along).
 */
public class TGPractiseAction extends TGPlayAction {

	public static final String NAME = "action.audio.practise";

	public static final String ATTRIBUTE_SESSION = "practice session";
	// the seed of the random choice of the turns
	public static final String ATTRIBUTE_SEED = "seed";
	// interleaved click-up as started (TGClickUpLadder), played instead of a session
	public static final String ATTRIBUTE_CLICK_UP = "click-up";
	// told what plays as an adapting click-up's tries join it (a Consumer<TGTimeline>); none: nothing told
	public static final String ATTRIBUTE_ALONG = "practice along";
	// the most tries an adapting click-up plays offline
	static final int MOST_TRIES = 50;

	// what this play plays, made as it starts
	private static final String ATTRIBUTE_COURSE = "practice course";
	// whether this play records (a track armed as it starts)
	private static final String ATTRIBUTE_RECORDING = "practice recording";
	// the session's recording and the tracks it records, while this play records
	private static final String ATTRIBUTE_SESSION_RECORDING = "practice session recording";
	private static final String ATTRIBUTE_ARMED = "practice armed";

	public TGPractiseAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		List<TGTrack> armed = TGAudioSession.getInstance(getContext()).getArmedTracks(song);
		TGPracticeCourse course = played(getContext(), context, armed.size());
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

	// played as recording plays, then its passes recorded and scored (adapting, each try's as it is played), and the
	// best kept once scored
	private void record(TGActionContext context, TGPracticeCourse course, TGSong song, List<TGTrack> armed, TGSessionRecording recording) {
		recording.follows(course);
		context.setAttribute(ATTRIBUTE_SESSION_RECORDING, recording);
		context.setAttribute(ATTRIBUTE_ARMED, armed);
		this.practise(context, course, song);
		if (!course.getAdapting().isPresent()) {
			TGRender render = context.getAttribute(ATTRIBUTE_RENDER);
			recording.record(TGAudioSession.getInstance(getContext()), armed, render.getTimeline(), render.getLatency());
		}
		recording.end();
	}

	// adapting to my scores, the tries played, recorded and scored one by one (see the class); else what plays at once
	protected TGRender render(TGActionContext context) {
		TGPracticeCourse course = context.getAttribute(ATTRIBUTE_COURSE);
		TGSessionRecording recording = context.getAttribute(ATTRIBUTE_SESSION_RECORDING);
		if (recording == null || !course.getAdapting().isPresent()) {
			return super.render(context);
		}
		return this.tries(context, course, course.getAdapting().get(), recording);
	}

	// the tries one by one, each recorded and scored, until the course has none decided to play, the stop sample is
	// reached or MOST_TRIES have played (the first one rendered for the latency); then what they played as a whole
	private TGRender tries(TGActionContext context, TGPracticeCourse course, TGPracticeAdapting adapting, TGSessionRecording recording) {
		Long stop = context.getAttribute(ATTRIBUTE_STOP_SAMPLE);
		Consumer<TGTimeline> along = context.getAttribute(ATTRIBUTE_ALONG);
		Tries tries = new Tries(context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG), TGAudioSession.getInstance(getContext()).getDevice().getSampleRate(),
			(stop != null ? stop : Long.MAX_VALUE), (along != null ? along : played -> {
			}));
		int latency = -1;
		while (tries.goOn(adapting)) {
			int from = tries.add(course);
			latency = (latency < 0 ? this.render(context, tries.played()).getLatency() : latency);
			recording.record(TGAudioSession.getInstance(getContext()), context.getAttribute(ATTRIBUTE_ARMED), tries.heard(), latency, from);
		}
		return this.render(context, tries.played());
	}

	/** An adapting click-up's tries played offline so far, one after the other, up to the stop sample. */
	private static final class Tries {

		private final TGSong song;
		private final int sampleRate;
		private final long stop;
		private final Consumer<TGTimeline> along;
		private final List<TGTurn> turns = new ArrayList<TGTurn>();
		private TGTimeline played;

		Tries(TGSong song, int sampleRate, long stop, Consumer<TGTimeline> along) {
			this.song = song;
			this.sampleRate = sampleRate;
			this.stop = stop;
			this.along = along;
			this.played = TGTimeline.of(song, this.turns, sampleRate);
		}

		// whether the next try plays: one is decided, fewer than MOST_TRIES have, and the stop sample is not reached
		boolean goOn(TGPracticeAdapting adapting) {
			return this.turns.size() < MOST_TRIES && adapting.isDecided() && !adapting.isClimbed() && this.played.length() < this.stop;
		}

		// the next try added (along told): where its measures start among those played
		int add(TGPracticeCourse course) {
			int from = this.played.count();
			this.turns.addAll(TGTurn.planned(this.song, course.next(), this.turns.size(), 0, course::clicks, this.sampleRate));
			this.played = TGTimeline.of(this.song, this.turns, this.sampleRate);
			this.along.accept(this.played);
			return from;
		}

		TGTimeline played() {
			return this.played;
		}

		// what played before the stop sample
		TGTimeline heard() {
			return this.played.until(this.stop);
		}
	}

	// a session that records plays as recording does
	protected boolean recording(TGActionContext context) {
		return Boolean.TRUE.equals(context.getAttribute(ATTRIBUTE_RECORDING));
	}

	// the click-up's course, recording so many tracks, if one is given (refused when it cannot adapt, saying why); else
	// the session's
	private static TGPracticeCourse played(TGContext context, TGActionContext actionContext, int recording) {
		TGClickUpLadder clickUp = actionContext.getAttribute(ATTRIBUTE_CLICK_UP);
		if (clickUp == null) {
			return course(context, actionContext.getAttribute(ATTRIBUTE_SESSION), actionContext.getAttribute(ATTRIBUTE_SEED));
		}
		try {
			return clickUp.course(MidiPlayer.getInstance(context).getCountDown()::clicks, recording);
		} catch (TGPracticeRefusal refusal) {
			throw new TGActionException(refusal.getMessage());
		}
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
