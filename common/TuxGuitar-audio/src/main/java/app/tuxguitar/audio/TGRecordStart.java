package app.tuxguitar.audio;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.action.TGAddRecordTrackAction;
import app.tuxguitar.audio.action.TGArmTrackAction;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGScoreRecordingAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.editor.action.edit.TGUndoAction;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Record, pressed: it sets up what is missing, records, shows the take made (setTakeShown), and scores the takes made (TGScoreRecordingAction: nothing with
 * scoring my takes off). With no track armed it arms the song's audio track (TGRecordTrack), or adds one and arms it, on
 * the input channel chosen for the input device: asked the first time (TGRecordInputQuestion) unless the device has only
 * one, then remembered for that device (TGRecordInputs). A track it added goes again when the recording makes no take. Refused (TGRecordRefusal.ofPress),
 * it sets nothing up, and the status line says why (TGStatusHint). Pressed where the song is edited; the rest runs on a
 * thread of its own, as the recording lasts until it is stopped. One per context.
 */
public final class TGRecordStart {

	private static final TGLog LOG = TGLog.get(TGRecordStart.class);

	private final TGContext context;
	private final Supplier<TGRecordConditions> conditions;
	// the input device's name
	private final Supplier<String> device;
	// looks for the audio devices again if the one to record from is missing
	private final Runnable look;
	private final Consumer<Runnable> thread;
	// from the press that records until its recording is scored
	private final AtomicBoolean underWay = new AtomicBoolean();
	// an app without a question records from the first channel
	private volatile TGRecordInputQuestion question = (device, channels, chosen) -> chosen.accept(1);
	private final TGRecordInputs inputs;

	private volatile BiConsumer<Integer, Integer> takeShown = (track, take) -> {
	};

	TGRecordStart(TGContext context, Supplier<TGRecordConditions> conditions, Supplier<String> device, Runnable look, Consumer<Runnable> thread) {
		this.context = context;
		this.conditions = conditions;
		this.device = device;
		this.look = look;
		this.thread = thread;
		this.inputs = new TGRecordInputs(context);
	}

	public static TGRecordStart getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGRecordStart.class.getName(),
			key -> new TGRecordStart(key, () -> TGRecordConditions.of(key, TGDocumentManager.getInstance(key).getSong()), TGLiveAudio.getInstance(key)::getInputName, TGLiveAudio.getInstance(key)::lookForInput, TGThreadManager.getInstance(key)::start));
	}

	public void setQuestion(TGRecordInputQuestion question) {
		this.question = question;
	}

	// told the audio track and the newest take a recording made on it, by numbers, to show them: of several armed tracks,
	// the first with a take. Not told of a recording that made none
	public void setTakeShown(BiConsumer<Integer, Integer> takeShown) {
		this.takeShown = takeShown;
	}

	// why it cannot record now, if it cannot; a missing device is looked for first, which ends what plays
	private TGRecordRefusal findRefusal() {
		TGRecordRefusal refusal = TGRecordRefusal.ofPress(this.conditions.get());
		if (refusal == null || !refusal.isMissingDevice()) {
			return refusal;
		}
		this.look.run();
		return TGRecordRefusal.ofPress(this.conditions.get());
	}

	// records from the tick
	public void press(long from) {
		TGRecordRefusal refusal = this.findRefusal();
		TGStatusHint.getInstance(this.context).recordPressed(refusal);
		if (refusal != null) {
			LOG.warn("recording refused: " + refusal);
		} else if (this.lacksATrack()) {
			this.chooseInput(channel -> this.start(from, OptionalInt.of(channel)));
		} else {
			this.start(from, OptionalInt.empty());
		}
	}

	// goes on, on a thread of its own, once a track is armed to record on, set up as Record does: for a practice session
	// that records. The input not chosen, or the track not added, it does not go on. Called where the song is edited
	public void withATrack(Runnable then) {
		if (this.lacksATrack()) {
			this.chooseInput(channel -> this.thread.accept(() -> {
				if (this.addTrack(channel)) {
					then.run();
				}
			}));
		} else {
			this.thread.accept(() -> {
				this.armATrack();
				then.run();
			});
		}
	}

	private TGSong song() {
		return TGDocumentManager.getInstance(this.context).getSong();
	}

	private boolean nothingIsArmed() {
		return TGAudioSession.getInstance(this.context).getArmedTracks(this.song()).isEmpty();
	}

	private boolean lacksATrack() {
		return this.nothingIsArmed() && TGRecordTrack.of(this.song()) == null;
	}

	private void chooseInput(IntConsumer chosen) {
		String device = this.device.get();
		int channels = TGAudioSession.getInstance(this.context).getDevice().getInputChannels();
		OptionalInt known = (channels == 1 ? OptionalInt.of(1) : this.inputs.get(device, channels));
		known.ifPresentOrElse(chosen, () -> this.question.ask(device, channels, channel -> {
			this.inputs.set(device, channel);
			chosen.accept(channel);
		}));
	}

	// on a thread of its own, unless one is under way
	private void start(long from, OptionalInt channel) {
		if (this.underWay.compareAndSet(false, true)) {
			this.thread.accept(() -> {
				try {
					this.record(from, channel);
				} finally {
					this.underWay.set(false);
				}
			});
		}
	}

	// on a track added on the channel, which goes again when the recording makes no take; without one, on the tracks
	// armed, else the song's audio track. A track that could not be added is not recorded on
	private void record(long from, OptionalInt channel) {
		if (!channel.isPresent()) {
			this.armATrack();
			this.showAndScore(this.record(from));
		} else if (this.addTrack(channel.getAsInt())) {
			TGActionContext recorded = this.record(from);
			if (madeNoTake(recorded)) {
				new TGActionProcessor(this.context, TGUndoAction.NAME).processOnCurrentThread();
			} else {
				this.showAndScore(recorded);
			}
		}
	}

	private TGActionContext record(long from) {
		return this.run(TGRecordAction.NAME, TGRecordAction.ATTRIBUTE_START, from);
	}

	private void showAndScore(TGActionContext recorded) {
		Map<TGTrack, Integer> firstTakes = recorded.getAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES);
		Optional.ofNullable(firstTakes).ifPresent(this::showTake);
		this.run(TGScoreRecordingAction.NAME, TGRecordAction.ATTRIBUTE_FIRST_TAKES, firstTakes);
	}

	// the newest take of the first track that has one of the recording: numbered from its first take on
	private void showTake(Map<TGTrack, Integer> firstTakes) {
		firstTakes.keySet().stream().filter(track -> track.getNextTakeNumber() > firstTakes.get(track)).findFirst()
			.ifPresent(track -> this.takeShown.accept(track.getNumber(), track.getNextTakeNumber() - 1));
	}

	private void armATrack() {
		if (this.nothingIsArmed()) {
			this.run(TGArmTrackAction.NAME, TGDocumentContextAttributes.ATTRIBUTE_TRACK, TGRecordTrack.of(this.song()));
		}
	}

	// whether it was added
	private boolean addTrack(int channel) {
		return Boolean.TRUE.equals(this.run(TGAddRecordTrackAction.NAME, TGAddRecordTrackAction.ATTRIBUTE_INPUT_CHANNEL, channel).getAttribute(TGActionBase.ATTRIBUTE_SUCCESS));
	}

	private static boolean madeNoTake(TGActionContext recorded) {
		Integer takes = recorded.getAttribute(TGRecordAction.ATTRIBUTE_TAKES);
		return takes == null || takes == 0;
	}

	private TGActionContext run(String action, String attribute, Object value) {
		TGActionProcessor processor = new TGActionProcessor(this.context, action);
		processor.setAttribute(attribute, value);
		TGActionContext context = processor.createActionContext();
		processor.processOnCurrentThread(context);
		return context;
	}
}
