package app.tuxguitar.audio;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.action.TGKeepSessionTakesAction;
import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.log.TGLog;

/**
 * A practice session that records, with "Record and score this session" on (README, Session takes): it needs a note
 * detector (refusal), and scores against the tab track asked once at Start. The passes it plays are recorded into the session's
 * takes (TGSessionTakes, apart from the song: practising makes no undo step), each prepared as it is made and scored by
 * the scoring queue, its scored measures going into the practice history and its result into the session's takes, its
 * score told the app as the last of the session it follows (TGPracticeUnderWay); when the session ends, once every pass is scored, the song keeps
 * the best take of each section, as one undo step (TGKeepSessionTakesAction), and the session's summary is shown
 * (TGScoringQueue.setSessionShown). Offline it records what the session played once it has played; live
 * (TGLiveSessionRecording) each pass is handed over as it is recorded. One per session, used where the song is edited.
 * A course that adapts to the scores (TGPracticeCourse.getAdapting) is told each pass's result there: its score; that
 * it had nothing to score (made); or, scoring it failed (logged), that it counts as made, its last score then reading
 * not scored.
 */
public final class TGSessionRecording {

	private static final TGLog LOG = TGLog.get(TGSessionRecording.class);

	// {0} the practice mode's name
	static final String DETECTOR_UNSUPPORTED = "audio.session.refusal.detector-unsupported";

	private final TGContext context;
	private final TGSongManager songManager;
	private final TGSong song;
	private final TGTrack tab;
	private final TGSessionTakes takes = new TGSessionTakes();
	// the course of the session it records, once told (on the thread that starts the session)
	private volatile TGPracticeCourse course;

	// the session of the song, scored against the tab track
	public TGSessionRecording(TGContext context, TGSongManager songManager, TGSong song, TGTrack tab) {
		this.context = context;
		this.songManager = songManager;
		this.song = song;
		this.tab = tab;
	}

	// the session it records is played by the course: its passes' scores are told the app as that session's
	public void follows(TGPracticeCourse course) {
		this.course = course;
	}

	// why a session of the mode (its name) that records cannot start: the note detector is not available on this
	// computer, as TuxGuitar's language says it; null when it can (one given, or a computer it runs on, where it can be
	// installed). Nothing is offered or downloaded
	public static String refusal(TGTakeScoring scoring, String mode) {
		if (scoring.isReady() || scoring.isAvailable()) {
			return null;
		}
		return TGMessagesManager.getProperty(DETECTOR_UNSUPPORTED, new Object[] {mode});
	}

	// the tracks a practice session of the song records: the armed ones, with "Record and score this session" on; none
	// with it off, whatever is armed (Record leaves its track armed)
	public static List<TGTrack> tracks(TGContext context, TGSong song) {
		return (TGSessionRecordingChoice.getInstance(context).isOn() ? TGAudioSession.getInstance(context).getArmedTracks(song) : Collections.emptyList());
	}

	// the passes the timeline played (the session's, as far as it played), recorded on the armed tracks from the
	// session's audio device, what is heard delayed by the compensation; each pass made a take of is scored
	public void record(TGAudioSession session, List<TGTrack> armed, TGTimeline played, int compensation) {
		this.record(session, armed, played, compensation, 0);
	}

	// the same, the passes from the played measure given (by index) on: an adapting session offline records each try
	// once it is played, before the next is decided
	public void record(TGAudioSession session, List<TGTrack> armed, TGTimeline played, int compensation, int from) {
		int before = this.takes.getTakes().size();
		TGRecording.session(this.songManager, this.song, session, compensation, this.takes).takes(armed, played, from);
		this.scoreFrom(before);
	}

	// live, where the song is edited: a whole pass recorded on the armed tracks (their samples, in their order) at that
	// moment (milliseconds since 1970 UTC); each take it made is scored
	void recorded(List<TGTrack> armed, TGSessionPass pass, List<float[][]> samples, long recordedAt) {
		int before = this.takes.getTakes().size();
		for (int index = 0; index < armed.size(); index++) {
			this.takes.keep(armed.get(index), samples.get(index), pass.getTimeline(), pass.getFirst(), pass.getLast(), recordedAt);
		}
		this.scoreFrom(before);
	}

	// the takes made from the one at the index on, each scored
	private void scoreFrom(int before) {
		this.takes.getTakes().subList(before, this.takes.getTakes().size()).forEach(this::score);
	}

	// prepared now, heard and judged by the scoring queue; a pass that cannot be prepared (no expected note there) is
	// left unscored, and one whose scoring fails is not scored
	private void score(TGSessionTake take) {
		try {
			TGScoringQueue.getInstance(this.context).submit(List.of(TGTakeScoring.getInstance(this.context).prepare(take.getTrack(), take.getTake(), take.getPlacement(), this.tab)),
				this::scored, reason -> this.failed(take, reason));
		} catch (TGScoringRefusal refused) {
			LOG.info("pass " + take.getTake().getNumber() + " not scored: " + refused.getMessage());
			this.adapting().ifPresent(adapting -> adapting.unscored(take.getPlan()));
		}
	}

	// scoring the pass failed: it counts as made, and the app shows it not scored
	private void failed(TGSessionTake take, String reason) {
		LOG.warn("pass " + take.getTake().getNumber() + " could not be scored: " + reason);
		this.adapting().ifPresent(adapting -> adapting.unscored(take.getPlan()));
		TGPracticeUnderWay.getInstance(this.context).setLastScore(this.course, TGPassScore.notScored(take.getPlan()));
	}

	// what decides the course's turns on the scores, if it adapts to them
	private Optional<TGPracticeAdapting> adapting() {
		TGPracticeCourse followed = this.course;
		return (followed != null ? followed.getAdapting() : Optional.empty());
	}

	// where the song is edited: each result's scored measures go into the practice history, and the result to its take
	private void scored(List<TGScoredTake> scored) {
		TGPracticeJournal history = TGPracticeJournal.getInstance(this.context);
		for (TGScoredTake result : scored) {
			history.add(this.song, TGPracticeHistory.of(result.getMeasures(), Collections.emptyList()));
			this.takes.scored(result).ifPresent(this::lastScored);
		}
	}

	// the session tells the app the score of the pass scored last, as its own (TGPracticeUnderWay: not once another
	// session has begun)
	private void lastScored(TGSessionTake take) {
		TGPassScore score = new TGPassScore(take.getPlan(), (int) Math.round(take.score()));
		TGPracticeUnderWay.getInstance(this.context).setLastScore(this.course, score);
		this.adapting().ifPresent(adapting -> adapting.scored(score));
	}

	// the session has ended: once every pass given is scored, the song keeps the best take of each section
	public void end() {
		TGScoringQueue.getInstance(this.context).afterScoring(this::keep);
	}

	// by the action, on a context of its own: one undo step (none when it keeps nothing)
	private void keep() {
		TGActionContext keeping = new TGActionContext() {
		};
		keeping.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, this.songManager);
		keeping.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, this.song);
		keeping.setAttribute(TGKeepSessionTakesAction.ATTRIBUTE_TAKES, this.takes.best());
		try {
			TGActionManager.getInstance(this.context).execute(TGKeepSessionTakesAction.NAME, keeping);
		} catch (TGActionException e) {
			LOG.warn("session takes not kept: " + e.getMessage());
		}
		this.showSummary(TGSessionSummary.of(this.takes.getTakes(), this.tab.getNumber()));
	}

	// shown when a pass was scored
	private void showSummary(TGSessionSummary summary) {
		if (!summary.isEmpty()) {
			TGScoringQueue.getInstance(this.context).showSession(summary);
		}
	}
}
