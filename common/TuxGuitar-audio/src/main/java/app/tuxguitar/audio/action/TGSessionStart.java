package app.tuxguitar.audio.action;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionErrorEvent;
import app.tuxguitar.action.TGActionEvent;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionInterceptor;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.action.TGActionPostExecutionEvent;
import app.tuxguitar.action.TGActionPreExecutionEvent;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGLiveDevice;
import app.tuxguitar.audio.TGLiveSessionRecording;
import app.tuxguitar.audio.TGSessionRecording;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.transport.TGArmedTracks;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventManager;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Starting interleaved practice or click-up live (editor-utils' TGTransportPractiseAction, TGTransportClickUpAction)
 * with an audio track armed records the session (README, Session takes). The start is checked first: refused, saying
 * why, without a note detector (TGSessionRecording.refusal) or a tab track (a TGActionException, the app's error
 * message); else, unless the start names the tab track to score against (ATTRIBUTE_TAB_TRACK), TuxGuitar asks which,
 * once (TGTakeScoring.chooseTabTrack: no question with one tab track) and the start does not run now: the answer runs
 * it again, with the track chosen; declining starts nothing. Without a live audio device to record from (none open, or
 * one that is not live) the start is refused too, before the question. The start that runs with a tab track records the
 * armed tracks, as Start finds them, on the live audio device (TGLiveSessionRecording, from just before the session
 * plays), into the session's recording (TGSessionRecording), and tells the start how many tracks it records
 * (TGTransportClickUpAction.ATTRIBUTE_RECORDING: a click-up adapting to my scores needs one); a start that fails records nothing. Without a track armed,
 * the start is as before. One per context, registered with its
 * action manager and events when installed (the app installs it at startup); installed, it also counts the armed tracks
 * for the UI (TGArmedTracks: the Click-Up panel offers "Adapt to my scores" only with one).
 */
public final class TGSessionStart implements TGActionInterceptor {

	// the tab track to score the session's passes against (a TGTrack); none: asked
	public static final String ATTRIBUTE_TAB_TRACK = "session tab track";
	// the session's live recording, from the start until it has run
	private static final String ATTRIBUTE_RECORDING = "session live recording";
	// {0} the practice mode's name
	private static final String NO_DEVICE = "audio.session.refusal.no-device";

	// the starts, each with the message of its practice mode's name
	private static final Map<String, String> STARTS = Map.of(TGTransportPractiseAction.NAME, "transport.practice.mode", TGTransportClickUpAction.NAME, "transport.click-up.mode");

	private final TGContext context;

	private TGSessionStart(TGContext context) {
		this.context = context;
	}

	public static TGSessionStart install(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGSessionStart.class.getName(), TGSessionStart::registered);
	}

	private static TGSessionStart registered(TGContext context) {
		TGSessionStart start = new TGSessionStart(context);
		TGActionManager.getInstance(context).addInterceptor(start);
		TGEventManager events = TGEventManager.getInstance(context);
		events.addListener(TGActionPreExecutionEvent.EVENT_TYPE, start::starting);
		events.addListener(TGActionPostExecutionEvent.EVENT_TYPE, start::started);
		events.addListener(TGActionErrorEvent.EVENT_TYPE, start::failed);
		TGArmedTracks.getInstance(context).setCounter(song -> TGAudioSession.getInstance(context).getArmedTracks(song).size());
		return start;
	}

	// a start with a track armed: refused without a note detector, a live audio device or a tab track; asked which tab
	// track unless it names one (then it runs now)
	public boolean intercept(String id, TGActionContext context) throws TGActionException {
		TGSong song = TGDocumentManager.getInstance(this.context).getSong();
		if (!STARTS.containsKey(id) || TGAudioSession.getInstance(this.context).getArmedTracks(song).isEmpty()) {
			return false;
		}
		TGTakeScoring scoring = TGTakeScoring.getInstance(this.context);
		String mode = TGMessagesManager.getProperty(STARTS.get(id));
		String refusal = TGSessionRecording.refusal(scoring, mode);
		if (refusal != null) {
			throw new TGActionException(refusal);
		}
		if (!(TGAudioSession.getInstance(this.context).getDevice() instanceof TGLiveDevice)) {
			throw new TGActionException(TGMessagesManager.getProperty(NO_DEVICE, new Object[] {mode}));
		}
		boolean asks = (context.getAttribute(ATTRIBUTE_TAB_TRACK) == null);
		if (asks) {
			this.ask(scoring, song, id, context);
		}
		return asks;
	}

	// the tab track asked; the start run again with the one chosen
	private void ask(TGTakeScoring scoring, TGSong song, String id, TGActionContext context) {
		try {
			scoring.chooseTabTrack(song, tab -> {
				context.setAttribute(ATTRIBUTE_TAB_TRACK, tab);
				TGActionManager.getInstance(this.context).execute(id, context);
			});
		} catch (TGScoringRefusal refused) {
			throw new TGActionException(refused.getMessage());
		}
	}

	// a start with a tab track is about to run: the armed tracks are recorded from now on, on a live device
	private void starting(TGEvent event) {
		TGActionContext context = event.getAttribute(TGEvent.ATTRIBUTE_SOURCE_CONTEXT);
		TGTrack tab = context.getAttribute(ATTRIBUTE_TAB_TRACK);
		if (STARTS.containsKey(event.getAttribute(TGActionEvent.ATTRIBUTE_ACTION_ID)) && tab != null) {
			context.removeAttribute(ATTRIBUTE_TAB_TRACK);
			this.record(context, tab);
		}
	}

	private void record(TGActionContext context, TGTrack tab) {
		TGLiveDevice device = (TGLiveDevice) TGAudioSession.getInstance(this.context).getDevice();
		TGDocumentManager document = TGDocumentManager.getInstance(this.context);
		TGSongManager songManager = document.getSongManager();
		TGSong song = document.getSong();
		List<TGTrack> armed = TGAudioSession.getInstance(this.context).getArmedTracks(song);
		TGSessionRecording recording = new TGSessionRecording(this.context, songManager, song, tab);
		context.setAttribute(TGTransportClickUpAction.ATTRIBUTE_RECORDING, armed.size());
		context.setAttribute(ATTRIBUTE_RECORDING, TGLiveSessionRecording.start(this.context, device, recording, armed,
			armed.stream().map(track -> songManager.getChannel(song, track.getChannelId()).getAudioInput()).collect(Collectors.toList())));
	}

	// the start ran: the recording follows the session it started
	private void started(TGEvent event) {
		TGLiveSessionRecording recording = this.recording(event);
		if (recording != null) {
			recording.follows(TGPracticeUnderWay.getInstance(this.context).getCourse());
		}
	}

	// the start failed: nothing is recorded
	private void failed(TGEvent event) {
		TGLiveSessionRecording recording = this.recording(event);
		if (recording != null) {
			recording.cancel();
		}
	}

	// the start's live recording, taken from its context with the tracks it records; none for another action
	private TGLiveSessionRecording recording(TGEvent event) {
		TGActionContext context = event.getAttribute(TGEvent.ATTRIBUTE_SOURCE_CONTEXT);
		TGLiveSessionRecording recording = context.getAttribute(ATTRIBUTE_RECORDING);
		context.removeAttribute(ATTRIBUTE_RECORDING);
		context.removeAttribute(TGTransportClickUpAction.ATTRIBUTE_RECORDING);
		return recording;
	}
}
