package app.tuxguitar.audio.action;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionErrorEvent;
import app.tuxguitar.action.TGActionEvent;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionInterceptor;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.action.TGActionPostExecutionEvent;
import app.tuxguitar.action.TGActionPreExecutionEvent;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.audio.TGLiveDevice;
import app.tuxguitar.audio.TGLiveSessionRecording;
import app.tuxguitar.audio.TGRecordConditions;
import app.tuxguitar.audio.TGRecordRefusal;
import app.tuxguitar.audio.TGRecordStart;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.TGSessionRecording;
import app.tuxguitar.audio.TGTrackInput;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventManager;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Starting interleaved practice or click-up live (editor-utils' TGTransportPractiseAction, TGTransportClickUpAction)
 * with "Record and score this session" on (TGSessionRecordingChoice) records the session (README, Session takes). The
 * start is checked first: refused, saying why (a TGActionException, the app's error message), on a computer the note
 * detector does not run on (TGSessionRecording.refusal), without the input chosen (looked for again first), a live audio device to record from (none open, or one
 * that is not live), a MIDI Port or an input to record with (TGRecordRefusal.ofSession), or a tab track. Then what is
 * missing is set up, one at a time: the note detector, its download offered; the tab track to score against, asked
 * where the song has several (TGTakeScoring.chooseTabTrack); a track armed, as Record sets one up
 * (TGRecordStart.withATrack). Each time the start does not run now, but again once that is there; declining any starts
 * nothing. The start that lacks nothing records the armed tracks, as Start finds them, on the live audio device
 * (TGLiveSessionRecording, from just before the session plays), into the session's recording (TGSessionRecording), and
 * tells the start how many tracks it records (TGTransportClickUpAction.ATTRIBUTE_RECORDING: a click-up adapting to my
 * scores needs one); a start that fails records nothing. Turned off, the start is as before, whatever is armed. One per
 * context, registered with its action manager and events when installed (the app installs it at startup); installed,
 * Play Mode offers the choice.
 */
public final class TGSessionStart implements TGActionInterceptor {

	// the tab track to score the session's passes against (a TGTrack); none: not chosen yet
	private static final String ATTRIBUTE_TAB_TRACK = "session tab track";
	// why the note detector could not be installed, for the start run again to be refused with
	private static final String ATTRIBUTE_REFUSAL = "session refusal";
	// that the audio devices were looked for again for this start (true)
	private static final String ATTRIBUTE_LOOKED = "session devices looked for";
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
		TGSessionRecordingChoice.getInstance(context).offer();
		return start;
	}

	// a start to be recorded: refused, or set up what it lacks (then it runs again); else it runs now
	public boolean intercept(String id, TGActionContext context) throws TGActionException {
		if (!STARTS.containsKey(id) || !TGSessionRecordingChoice.getInstance(this.context).isOn()) {
			return false;
		}
		TGSong song = TGDocumentManager.getInstance(this.context).getSong();
		if (this.looksForDevices(context, () -> this.runAgain(id, song, context))) {
			return true;
		}
		this.refuse(TGMessagesManager.getProperty(STARTS.get(id)), song, context);
		Optional<Runnable> missing = this.missing(song, context, () -> this.runAgain(id, song, context));
		missing.ifPresent(Runnable::run);
		return missing.isPresent();
	}

	// whether the input to record from is missing and looked for now, once for a start, which runs again after: where the
	// song is edited, as the app opens devices there
	private boolean looksForDevices(TGActionContext context, Runnable then) {
		boolean looked = Boolean.TRUE.equals(context.getAttribute(ATTRIBUTE_LOOKED));
		context.removeAttribute(ATTRIBUTE_LOOKED);
		TGLiveAudio audio = TGLiveAudio.getInstance(this.context);
		if (looked || !audio.isWorthLooking()) {
			return false;
		}
		context.setAttribute(ATTRIBUTE_LOOKED, true);
		TGScoringQueue.getInstance(this.context).onSongThread(() -> {
			audio.lookForInput();
			then.run();
		});
		return true;
	}

	// the first reason the session cannot be recorded that holds, if any; the only tab track is the one chosen
	private void refuse(String mode, TGSong song, TGActionContext context) {
		String failed = context.getAttribute(ATTRIBUTE_REFUSAL);
		context.removeAttribute(ATTRIBUTE_REFUSAL);
		Stream.<Supplier<String>>of(() -> failed, () -> TGSessionRecording.refusal(TGTakeScoring.getInstance(this.context), mode), () -> this.withoutTheInputChosen(song), () -> this.withoutADevice(mode), () -> this.withoutAnInput(song))
			.map(Supplier::get).filter(Objects::nonNull).findFirst().ifPresent(refusal -> {
				throw new TGActionException(refusal);
			});
		try {
			TGTakeScoring.onlyTabTrack(song).ifPresent(tab -> context.setAttribute(ATTRIBUTE_TAB_TRACK, tab));
		} catch (TGScoringRefusal refused) {
			throw new TGActionException(refused.getMessage());
		}
	}

	private String withoutTheInputChosen(TGSong song) {
		TGRecordConditions now = TGRecordConditions.of(this.context, song);
		return (TGRecordRefusal.INPUT_MISSING.holds(now) ? TGRecordRefusal.INPUT_MISSING.say(now) : null);
	}

	private String withoutADevice(String mode) {
		boolean live = TGAudioSession.getInstance(this.context).getDevice() instanceof TGLiveDevice;
		return (live ? null : TGMessagesManager.getProperty(NO_DEVICE, new Object[] {mode}));
	}

	private String withoutAnInput(TGSong song) {
		TGRecordConditions now = TGRecordConditions.of(this.context, song);
		TGRecordRefusal refusal = TGRecordRefusal.ofSession(now);
		return (refusal != null ? refusal.say(now) : null);
	}

	// what sets up the first thing the recording lacks, going on once it is there; none when it lacks nothing. What asks
	// me something does so where the song is edited
	private Optional<Runnable> missing(TGSong song, TGActionContext context, Runnable then) {
		TGScoringQueue queue = TGScoringQueue.getInstance(this.context);
		if (!TGTakeScoring.getInstance(this.context).isReady()) {
			return Optional.of(() -> queue.prepareDetector(then, refusal -> {
				context.setAttribute(ATTRIBUTE_REFUSAL, refusal);
				then.run();
			}));
		}
		if (context.getAttribute(ATTRIBUTE_TAB_TRACK) == null) {
			return Optional.of(() -> queue.onSongThread(() -> this.askTabTrack(song, context, then)));
		}
		if (TGSessionRecording.tracks(this.context, song).isEmpty()) {
			return Optional.of(() -> queue.onSongThread(() -> TGRecordStart.getInstance(this.context).withATrack(then)));
		}
		return Optional.empty();
	}

	private void askTabTrack(TGSong song, TGActionContext context, Runnable then) {
		try {
			TGTakeScoring.getInstance(this.context).chooseTabTrack(song, tab -> {
				context.setAttribute(ATTRIBUTE_TAB_TRACK, tab);
				then.run();
			});
		} catch (TGScoringRefusal gone) {
			// its tab tracks went while the start waited: refused as it runs again
			then.run();
		}
	}

	// on a thread of its own, as the app starts it; refused then, the app shows why (the action's error event). Another
	// song opened while it waited (for the download, which takes a while), it was not to be started on that one
	private void runAgain(String id, TGSong song, TGActionContext context) {
		if (song == TGDocumentManager.getInstance(this.context).getSong()) {
			TGThreadManager.getInstance(this.context).start(() -> new TGActionProcessor(this.context, id).processOnCurrentThread(context));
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
		List<TGTrack> armed = TGSessionRecording.tracks(this.context, song);
		TGSessionRecording recording = new TGSessionRecording(this.context, songManager, song, tab);
		context.setAttribute(TGTransportClickUpAction.ATTRIBUTE_RECORDING, armed.size());
		context.setAttribute(ATTRIBUTE_RECORDING, TGLiveSessionRecording.start(this.context, device, recording, armed,
			armed.stream().map(track -> TGTrackInput.of(songManager, song, track)).collect(Collectors.toList())));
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
