package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.MapProperties;
import app.tuxguitar.audio.TestBackend;
import app.tuxguitar.midi.synth.TGSynthModel;
import app.tuxguitar.audio.action.TGKeepDefaultInstrumentAction;
import app.tuxguitar.audio.action.TGKeepSessionTakesAction;
import app.tuxguitar.audio.action.TGKeepTakeScoresAction;
import app.tuxguitar.audio.undo.TGUndoableScoreController;
import app.tuxguitar.audio.undo.TGUndoableSessionTakesController;
import app.tuxguitar.audio.action.TGRecordingVeto;
import app.tuxguitar.audio.action.TGAddRecordTrackAction;
import app.tuxguitar.audio.action.TGArmTrackAction;
import app.tuxguitar.audio.action.TGSessionStart;
import app.tuxguitar.audio.action.TGSetPluginStateAction;
import app.tuxguitar.audio.undo.TGSoundChainUndo;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.composition.TGChangeTempoRangeAction;
import app.tuxguitar.editor.action.composition.TGChangeTimeSignatureAction;
import app.tuxguitar.editor.action.edit.TGRedoAction;
import app.tuxguitar.editor.action.edit.TGUndoAction;
import app.tuxguitar.editor.practice.TGPracticeEdits;
import app.tuxguitar.editor.action.measure.TGPasteMeasureAction;
import app.tuxguitar.editor.action.measure.TGRemoveMeasureRangeAction;
import app.tuxguitar.editor.action.note.TGChangeNoteAction;
import app.tuxguitar.editor.action.measure.TGCopyMeasureFromAction;
import app.tuxguitar.editor.action.track.TGAddNewTrackAction;
import app.tuxguitar.editor.action.track.TGSetTrackChannelAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.audio.TGAudioSaving;
import app.tuxguitar.audio.TGLiveTakes;
import app.tuxguitar.audio.TGNoteEntry;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.file.TGLoadSongAction;
import app.tuxguitar.editor.action.file.TGReadSongAction;
import app.tuxguitar.editor.action.file.TGWriteSongAction;
import app.tuxguitar.util.properties.TGPropertiesManager;
import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGSoundChain;
import app.tuxguitar.midi.synth.TGProgram;
import app.tuxguitar.midi.synth.TGProgramElement;
import app.tuxguitar.midi.synth.impl.GervillProcessor;
import app.tuxguitar.midi.synth.impl.GervillProcessorFactory;
import app.tuxguitar.vst3.TGVst3Element;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.audio.TGTakeSpan;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.channel.TGAddChannelAction;
import app.tuxguitar.editor.action.channel.TGUpdateChannelAction;
import app.tuxguitar.editor.action.measure.TGAddMeasureAction;
import app.tuxguitar.editor.action.measure.TGInsertMeasuresAction;
import app.tuxguitar.editor.action.measure.TGRemoveMeasureAction;
import app.tuxguitar.editor.action.song.TGCopySongFromAction;
import app.tuxguitar.editor.action.composition.TGChangeTempoAction;
import app.tuxguitar.editor.action.track.TGAddTrackAction;
import app.tuxguitar.editor.action.track.TGCloneTrackAction;
import app.tuxguitar.editor.action.track.TGCopyTrackFromAction;
import app.tuxguitar.editor.action.track.TGMoveTrackDownAction;
import app.tuxguitar.editor.action.track.TGMoveTrackUpAction;
import app.tuxguitar.editor.action.track.TGRemoveTrackAction;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.TGUndoableBuffer;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.editor.undo.TGUndoableManager;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;

/**
 * The state of one scenario: the song of a document (so undo works on it), the action context the steps run actions
 * on, the audio device, and what the steps remember to compare with later. Cucumber makes one per scenario and gives
 * it to every step class that takes it in its constructor.
 *
 * An action runs as the app runs it: on a context whose outcome of an earlier action is cleared, and, when the app maps
 * an undoable controller to it (desktop's TGActionConfigMap), wrapped by that controller, its edit kept for undo when
 * there is one. The actions undo and redo run by name are mapped, as the app maps every action.
 */
public class AudioWorld {

	// TuxGuitar's messages, English: they name the General MIDI programs and a new song's channel and track. Spoken before
	// each scenario's song is made, so every scenario's song is named alike, whatever a test before spoke
	{
		TuxGuitarMessages.speak(Map.of());
	}

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGUndoableBuffer undoHistory = new TGUndoableBuffer();
	// the undo history remembered last
	private List<Object> historyBefore;
	private final TestInterface device = new TestInterface();
	private final ReportingEffects reporting = new ReportingEffects();
	private final KeptThreads threads = new KeptThreads();
	private float[][] live;
	private boolean wired;
	private final Map<String, float[]> takeSamples = new HashMap<String, float[]>();
	private SongPosition playedClick;
	// the file exported last, as read back, on the timeline it follows
	private Heard exported;
	// the TuxGuitar file saved last
	private byte[] saved;
	// the TuxGuitar file opened last, and what its reader warned opening it
	private byte[] opened;
	private List<String> warnings;
	// what the last action run by attempt said when it refused (null: it did not say)
	private String refusal;

	public AudioWorld() {
		this.fixture.map(new TGAddTrackAction(this.fixture.context), new TGRemoveTrackAction(this.fixture.context),
			new TGCloneTrackAction(this.fixture.context), new TGMoveTrackUpAction(this.fixture.context),
			new TGMoveTrackDownAction(this.fixture.context), new TGCopyTrackFromAction(this.fixture.context),
			new TGAddChannelAction(this.fixture.context), new TGAddMeasureAction(this.fixture.context),
			new TGRemoveMeasureAction(this.fixture.context), new TGInsertMeasuresAction(this.fixture.context),
			new TGCopySongFromAction(this.fixture.context), new TGChangeTempoAction(this.fixture.context),
			new TGUpdateChannelAction(this.fixture.context), new TGWriteSongAction(this.fixture.context),
			new TGReadSongAction(this.fixture.context), new TGLoadSongAction(this.fixture.context), new TGCopyMeasureFromAction(this.fixture.context));
		TGAudioSaving.install(this.fixture.context);
		// as the app sounds a note entered (the threads the player starts for it are kept until a step runs them)
		TGNoteEntry.install(this.fixture.context);
		// as the app plays audio tracks' takes live on the TuxGuitar Synthesizer
		TGLiveTakes.install(this.fixture.context);
		// as the app has edits during an interleaved practice session checked or end it
		TGPracticeEdits.install(this.fixture.context);
		TGThreadManager.getInstance(this.fixture.context).setThreadHandler(this.threads);
		// a gesture in a plugin's editor changes the song by an action the module runs (the first change in a default
		// instrument's editor keeps it in the song): the app maps them, undoable however they are run
		this.fixture.map(new TGSetPluginStateAction(this.fixture.context), new TGKeepDefaultInstrumentAction(this.fixture.context));
		UndoableActions.install(this.fixture.context, TGSetPluginStateAction.NAME, TGSoundChainUndo.controller(TGSetPluginStateAction.NAME));
		UndoableActions.install(this.fixture.context, TGKeepDefaultInstrumentAction.NAME, TGSoundChainUndo.controller(TGKeepDefaultInstrumentAction.NAME));
		// scoring keeps its results by an action the module runs once the takes are scored (TGScoringQueue): undoable
		this.fixture.map(new TGKeepTakeScoresAction(this.fixture.context));
		UndoableActions.install(this.fixture.context, TGKeepTakeScoresAction.NAME, new TGUndoableScoreController());
		// a practice session that records keeps its best takes, once scored, by an action the module runs: undoable
		this.fixture.map(new TGKeepSessionTakesAction(this.fixture.context));
		UndoableActions.install(this.fixture.context, TGKeepSessionTakesAction.NAME, new TGUndoableSessionTakesController());
		// as the app checks a practice session's start, which may record, setting up what it lacks
		this.fixture.giveContexts();
		this.fixture.map(new TGArmTrackAction(this.fixture.context), new TGAddRecordTrackAction(this.fixture.context));
		TGSessionStart.install(this.fixture.context);
		TGUndoableManager.getInstance(this.fixture.context).setBuffer(this.undoHistory);
		TGPropertiesManager.getInstance(this.fixture.context).setPropertiesFactory(MapProperties::new);
		// as the app refuses, during a recording, the editing actions it disables while playing (desktop's
		// TGActionConfigMap, DISABLE_ON_PLAY), among those the steps run
		TGRecordingVeto.getInstance(this.fixture.context).refuse(TGAddTrackAction.NAME, TGAddNewTrackAction.NAME,
			TGRemoveTrackAction.NAME, TGCloneTrackAction.NAME, TGCopyTrackFromAction.NAME, TGAddChannelAction.NAME,
			TGAddMeasureAction.NAME, TGRemoveMeasureAction.NAME, TGRemoveMeasureRangeAction.NAME, TGInsertMeasuresAction.NAME,
			TGPasteMeasureAction.NAME, TGChangeTempoAction.NAME, TGChangeTempoRangeAction.NAME, TGChangeTimeSignatureAction.NAME,
			TGSetTrackChannelAction.NAME, TGChangeNoteAction.NAME, TGUndoAction.NAME, TGRedoAction.NAME);
	}

	Heard exported() {
		return this.exported;
	}

	void setExported(Heard exported) {
		this.exported = exported;
	}

	// what the VST3 effects that closed were told
	public ReportingEffects reporting() {
		return this.reporting;
	}

	public SongActionFixture fixture() {
		return this.fixture;
	}

	// the threads TuxGuitar started, not run yet
	KeptThreads threads() {
		return this.threads;
	}

	// what the output sounded when the song played live last, left and right
	float[][] live() {
		return this.live;
	}

	void setLive(float[][] live) {
		this.live = live;
	}

	// from now on the Test Interface's output is wired back to its input (see TestBackend.loopback)
	void wire() {
		this.wired = true;
	}

	// the native backend live: the Test Interface's, with its latencies (as reported), its input the player's signal
	// or, wired, its own output
	TestBackend backend() {
		int input = this.device.getInputLatency();
		int output = this.device.getOutputLatency();
		return (this.wired ? TestBackend.loopback(this.device.getSampleRate(), input, output) : new TestBackend(this.device, input, output));
	}

	// the TuxGuitar Synthesizer the player plays live on (the MIDI Port's)
	TGSynthModel synthesizer() {
		return (TGSynthModel) MidiPlayer.getInstance(this.fixture.context).getSynthesizerProxy().getMidiSynthesizer();
	}

	// the document's song: the one opened last
	public TGSong song() {
		return TGDocumentManager.getInstance(this.fixture.context).getSong();
	}

	public byte[] saved() {
		return this.saved;
	}

	void setSaved(byte[] saved) {
		this.saved = saved;
	}

	public byte[] opened() {
		return this.opened;
	}

	public List<String> warnings() {
		return this.warnings;
	}

	// opens the file as the app opens a .tg file (format code "tg"): the document's song is then the one read, and the
	// actions the steps run act on it
	public void open(byte[] file) {
		this.opened = file;
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGReadSongAction.ATTRIBUTE_INPUT_STREAM, new java.io.ByteArrayInputStream(file));
		context.setAttribute(TGReadSongAction.ATTRIBUTE_FORMAT_CODE, "tg");
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, this.fixture.songManager);
		TGSong before = song();
		TGActionManager.getInstance(this.fixture.context).execute(TGReadSongAction.NAME, context);
		org.junit.jupiter.api.Assertions.assertNotSame(before, song(), "the song read is the document's");
		this.warnings = context.getAttribute(TGReadSongAction.WARNINGS);
		this.fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, song());
	}

	// track numbers start at 1
	public TGTrack track(int number) {
		return this.fixture.songManager.getTrack(song(), number);
	}

	public TGTrack lastTrack() {
		return this.fixture.songManager.getLastTrack(song());
	}

	public TGChannel channel(TGTrack track) {
		return this.fixture.songManager.getChannel(song(), track.getChannelId());
	}

	public TGAudioSession session() {
		return TGAudioSession.getInstance(this.fixture.context);
	}

	public TestInterface device() {
		return this.device;
	}

	// where the player's one click is played, when it plays one
	void setPlayedClick(SongPosition position) {
		this.playedClick = position;
	}

	SongPosition playedClick() {
		return this.playedClick;
	}

	public void execute(TGActionBase action) {
		this.fixture.actionContext.setAttribute(TGActionBase.ATTRIBUTE_SUCCESS, null);
		this.fixture.execute(action);
	}

	// the action, which may refuse saying why (a TGActionException, whose message the app shows): its message is kept
	public void attempt(TGActionBase action) {
		this.refusal = null;
		try {
			this.execute(action);
		} catch (TGActionException refused) {
			this.refusal = refused.getMessage();
		}
	}

	String refusal() {
		return this.refusal;
	}

	// what a step's own check refused, saying why (null: it did not refuse)
	void setRefusal(String refusal) {
		this.refusal = refusal;
	}

	/** Starting practice as set, which may be refused saying why. */
	interface Starting<T> {
		T start() throws TGPracticeRefusal;
	}

	// what starting practice gives, or null when it is refused: then the reason is the refusal
	<T> T start(Starting<T> starting) {
		this.refusal = null;
		try {
			return starting.start();
		} catch (TGPracticeRefusal refused) {
			this.refusal = refused.getMessage();
			return null;
		}
	}

	// what starting the practice named gave, which must have been accepted
	<T> T accepted(T started, String practice) {
		if (started == null) {
			throw new IllegalStateException(practice + " was refused: " + this.refusal);
		}
		return started;
	}

	public void executeUndoable(TGActionBase action, TGUndoableActionController controller) {
		this.fixture.actionContext.setAttribute(TGActionBase.ATTRIBUTE_SUCCESS, null);
		TGUndoableEdit started = controller.startUndoable(this.fixture.context, this.fixture.actionContext);
		this.fixture.execute(action);
		TGUndoableEdit edit = controller.endUndoable(this.fixture.context, this.fixture.actionContext, started);
		if (edit != null) {
			TGUndoableManager.getInstance(this.fixture.context).addEdit(edit);
		}
	}

	// as executeUndoable, for an action that may refuse saying why (as attempt): its message is kept, and a refused action
	// is no undo step
	public void attemptUndoable(TGActionBase action, TGUndoableActionController controller) {
		this.refusal = null;
		try {
			this.executeUndoable(action, controller);
		} catch (TGActionException refused) {
			this.refusal = refused.getMessage();
		}
	}

	// the player (the scenario's musician) plays along with what is about to be played, as the output sounds it
	public void playAlong(long start, long stop, int passes) {
		MidiPlayerMode mode = MidiPlayer.getInstance(this.fixture.context).getMode();
		this.device.setPlayed(new TGTimeline(song(), TGSongTime.play(song(), mode, start, stop, passes), this.device.getSampleRate()));
		this.device.setChainDelay(this.chainDelay());
	}

	// plugin delay compensation as the README defines it: the slowest sound chain (a General MIDI source's is Gervill's
	// latency), a muted track's too; the built-in click (Count In, the Metronome) adds none. Of the test plugins, Test
	// Latency and Test Click delay by their one parameter, Latency; a disabled effect does not count
	int chainDelay() {
		int delay = 0;
		Iterator<TGTrack> tracks = song().getTracks();
		while (tracks.hasNext()) {
			TGProgram chain = TGSoundChain.get(channel(tracks.next()));
			delay = Math.max(delay, this.sourceLatency(chain.getReceiver()) + effectsLatency(chain));
		}
		return delay;
	}

	// a General MIDI source's is Gervill's at the device's rate
	private int sourceLatency(TGProgramElement source) {
		return (GervillProcessorFactory.TYPE.equals(source.getType()) ? GervillProcessor.latency(this.device.getSampleRate()) : latency(source));
	}

	// the enabled effects'
	private static int effectsLatency(TGProgram chain) {
		return IntStream.range(0, chain.countOutputs()).mapToObj(chain::getOutput).filter(TGProgramElement::isEnabled).mapToInt(AudioWorld::latency).sum();
	}

	private static int latency(TGProgramElement element) {
		boolean delays = TGVst3Element.isVst3(element) && Arrays.asList("Test Latency", "Test Click").contains(TGVst3Element.getName(element));
		return (int) (delays ? element.getParameters().entrySet().stream().filter(parameter -> parameter.getKey().startsWith("vst3.parameter."))
			.mapToLong(parameter -> Math.round(Double.parseDouble(parameter.getValue()))).sum() : 0);
	}

	// runs the action on a thread of its own and an action context of its own, as the app runs a recording on the audio
	// thread while actions go on; its undoable edit is kept as executeUndoable keeps it
	public Thread executeInBackground(TGActionBase action, TGUndoableActionController controller, Map<String, Object> attributes) {
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, this.fixture.songManager);
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, song());
		attributes.forEach(context::setAttribute);
		this.fixture.map(action);
		Thread thread = new Thread(() -> {
			TGUndoableEdit started = controller.startUndoable(this.fixture.context, context);
			try {
				TGActionManager.getInstance(this.fixture.context).execute(action.getName(), context);
			} catch (TGActionException e) {
				throw new IllegalStateException(e);
			}
			TGUndoableEdit edit = controller.endUndoable(this.fixture.context, context, started);
			if (edit != null) {
				TGUndoableManager.getInstance(this.fixture.context).addEdit(edit);
			}
		});
		thread.start();
		return thread;
	}

	public boolean succeeded() {
		return Boolean.TRUE.equals(this.fixture.actionContext.getAttribute(TGActionBase.ATTRIBUTE_SUCCESS));
	}

	// remembers the undo history as it stands, before what a scenario checks leaves it as it was
	void rememberUndoHistory() {
		this.historyBefore = this.undoHistory();
	}

	List<Object> rememberedUndoHistory() {
		return this.historyBefore;
	}

	// the undo history as it stands: its edits, then where the next one goes
	public List<Object> undoHistory() {
		List<Object> history = new ArrayList<Object>(this.undoHistory.getEdits());
		history.add(this.undoHistory.getIndexOfNextAdd());
		return history;
	}

	// keeps a copy of the samples of the track's takes not kept yet, to compare with later
	public void rememberTakes(int trackNumber) {
		for (TGTakeSpan span : TGTakes.list(track(trackNumber))) {
			this.takeSamples.putIfAbsent(key(trackNumber, span.getTake().getNumber()), samples(span.getTake()));
		}
	}

	public float[] rememberedSamples(int trackNumber, int takeNumber) {
		return this.takeSamples.get(key(trackNumber, takeNumber));
	}

	// a mono take's samples, or a stereo one's left side
	public static float[] samples(TGTake take) {
		return samples(take, 0);
	}

	public static float[] samples(TGTake take, int side) {
		float[] samples = new float[take.countSamples()];
		for (int i = 0; i < samples.length; i++) {
			samples[i] = take.getSample(side, i);
		}
		return samples;
	}

	// the numbers of the track's takes remembered
	public List<Integer> rememberedTakes(int trackNumber) {
		List<Integer> takes = new ArrayList<Integer>();
		this.takeSamples.keySet().stream().filter(key -> key.startsWith(trackNumber + ":")).forEach(key -> takes.add(Integer.valueOf(key.substring(key.indexOf(':') + 1))));
		return takes;
	}

	private static String key(int trackNumber, int takeNumber) {
		return trackNumber + ":" + takeNumber;
	}
}
