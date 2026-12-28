package app.tuxguitar.audio.action;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGLiveDevice;
import app.tuxguitar.audio.TGLiveRecording;
import app.tuxguitar.audio.TGRecordConditions;
import app.tuxguitar.audio.TGRecordRefusal;
import app.tuxguitar.audio.TGStatusHint;
import app.tuxguitar.audio.TGRecording;
import app.tuxguitar.audio.TGRender;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;

/**
 * Records the armed tracks while the song plays from a position until another one is reached in the last pass, or
 * until that pass ends. It needs no practice session under way, an armed track, the TuxGuitar Synthesizer as the MIDI
 * Port and an audio device (the session's: none when the native audio library did not load or the devices did not
 * open): refused without one of them, quietly, saying why on the app's status line (TGRecordRefusal, TGStatusHint) and
 * in the log; else it succeeds, whether or not it made a take (ATTRIBUTE_TAKES says how many). What was
 * heard while recording is left in the context as TGPlayAction.ATTRIBUTE_RENDER. While it runs, the session says a
 * recording is under way. The measures its takes recorded are practice: TuxGuitar's practice journal is told them. It leaves in the context the first take number each armed track gave a take of it
 * (ATTRIBUTE_FIRST_TAKES), for scoring the takes it made: run TGScoreRecordingAction after it, once its undo step is
 * kept, so the scores are an undo step of their own.
 *
 * On the live audio device (TGLiveDevice the session's device) it records live instead: it plays the song from the
 * start position until the player stops (I stop it, the song or the last pass of Play looped ends), the recording
 * running on for one round trip, and returns then; the app runs it on a thread of its own.
 */
public class TGRecordAction extends TGActionBase {

	private static final TGLog LOG = TGLog.get(TGRecordAction.class);

	public static final String NAME = "action.audio.record";

	public static final String ATTRIBUTE_START = "start";
	public static final String ATTRIBUTE_STOP = "stop";
	public static final String ATTRIBUTE_PASSES = "passes";
	// where I stopped: a sample of what plays, from where playing starts (none: at the stop position)
	public static final String ATTRIBUTE_STOP_SAMPLE = "stop sample";
	// how many takes it made
	public static final String ATTRIBUTE_TAKES = "takes";
	// the number of the first take it made on each armed track (a Map of TGTrack to Integer), for TGScoreRecordingAction
	public static final String ATTRIBUTE_FIRST_TAKES = "first takes";

	public TGRecordAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		context.removeAttribute(ATTRIBUTE_FIRST_TAKES);
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		TGAudioSession session = TGAudioSession.getInstance(getContext());
		MidiPlayer player = MidiPlayer.getInstance(getContext());
		TGRecordRefusal refusal = TGRecordRefusal.of(TGRecordConditions.of(getContext(), song));
		TGStatusHint.getInstance(getContext()).recordPressed(refusal);
		if (refusal != null) {
			LOG.warn("recording refused: " + refusal);
			return;
		}
		List<TGTrack> tracks = session.getArmedTracks(song);
		Map<TGTrack, Integer> firstTakes = new LinkedHashMap<TGTrack, Integer>();
		tracks.forEach(track -> firstTakes.put(track, track.getNextTakeNumber()));
		context.setAttribute(ATTRIBUTE_FIRST_TAKES, firstTakes);
		TGRecordingVeto.getInstance(getContext());
		session.setRecording(true);
		try {
			LOG.info("recording started: " + tracks.size() + " armed tracks, from tick " + context.getAttribute(ATTRIBUTE_START));
			int takes = (session.getDevice() instanceof TGLiveDevice ? this.recordLive(context, song, (TGLiveDevice) session.getDevice(), player, tracks) : this.record(context, song, session, tracks));
			LOG.info("recording ended: " + takes + " takes");
			context.setAttribute(ATTRIBUTE_TAKES, takes);
			context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
		} finally {
			session.setRecording(false);
		}
	}

	private int record(TGActionContext context, TGSong song, TGAudioSession session, List<TGTrack> tracks) {
		TGRender render = TGPlayAction.play(getContext(), context, getSongManager(context), true);
		context.setAttribute(TGPlayAction.ATTRIBUTE_RENDER, render);
		TGRecording recording = new TGRecording(getSongManager(context), song, session, render.getLatency(), TGPracticeJournal.getInstance(getContext()).sink(song));
		return recording.record(tracks, render.getTimeline());
	}

	// live: the player plays from the start position until it stops, the recording running on for one round trip (see
	// TGLiveRecording); this thread waits for it
	private int recordLive(TGActionContext context, TGSong song, TGLiveDevice device, MidiPlayer player, List<TGTrack> tracks) {
		TGLiveRecording recording = TGLiveRecording.start(getContext(), device);
		player.setTickPosition(context.getAttribute(ATTRIBUTE_START));
		try {
			player.play();
		} catch (MidiPlayerException e) {
			throw new IllegalStateException(e);
		}
		return recording.end(getSongManager(context), song, tracks);
	}
}
