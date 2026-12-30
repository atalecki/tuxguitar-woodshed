package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.action.TGAddRecordTrackAction;
import app.tuxguitar.audio.action.TGArmTrackAction;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGScoreRecordingAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.edit.TGUndoAction;
import app.tuxguitar.editor.action.track.TGRemoveTrackAction;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.editor.undo.TGUndoableManager;
import app.tuxguitar.editor.undo.impl.track.TGUndoableAddTrackController;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Record, pressed, on a song of one guitar track: what it sets up before it records, and what it leaves. The recording
 * itself is a double that notes where it starts and the armed tracks with their input channel ("records from 960 on 2:1"
 * is track 2, input channel 1), and makes as many takes on each as the test says; the take shown is noted, and what is
 * scored ("scores 2 from 1": track 2, from its take 1). The device is
 * "Scarlett", with two inputs unless the test says otherwise.
 */
class TestRecordStart {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGAudioSession session = TGAudioSession.getInstance(this.fixture.context);
	private final List<String> log = new ArrayList<String>();
	private final LaterRuns threads = new LaterRuns();
	private TGRecordConditions conditions = new TGRecordConditions(null, false, true, OptionalInt.of(2), Optional.empty());
	private String device = "Scarlett";
	private int channels = 2;
	private int takes = 1;
	private IntConsumer answer;
	// what looking for audio devices brings
	private Runnable looks = () -> {
	};
	private final TGRecordStart start = new TGRecordStart(this.fixture.context, () -> this.conditions, () -> this.device, () -> this.looks.run(), this.threads::add);

	TestRecordStart() {
		TGContext context = this.fixture.context;
		KeptSettings.install(context);
		this.session.setDevice(new SilentDevice() {
			public int getInputChannels() {
				return TestRecordStart.this.channels;
			}
		});
		this.fixture.giveContexts();
		this.fixture.map(new UndoableAdd(context), new TGArmTrackAction(context), new TGUndoAction(context), new TGRemoveTrackAction(context), new Recording(context), new Scoring(context));
		this.start.setQuestion((device, channels, chosen) -> {
			this.log.add("asks " + device + " x" + channels);
			this.answer = chosen;
		});
		this.start.setTakeShown((track, take) -> this.log.add("shows take " + take + " of " + track));
	}

	/** Adding the track, kept as an undo step as the app keeps it. */
	private static final class UndoableAdd extends TGAddRecordTrackAction {
		private final TGUndoableAddTrackController undoable = new TGUndoableAddTrackController();

		UndoableAdd(TGContext context) {
			super(context);
		}

		protected void processAction(TGActionContext context) {
			TGUndoableEdit started = this.undoable.startUndoable(getContext(), context);
			super.processAction(context);
			TGUndoableManager.getInstance(getContext()).addEdit(this.undoable.endUndoable(getContext(), context, started));
		}
	}

	private final class Recording extends TGActionBase {
		Recording(TGContext context) {
			super(context, TGRecordAction.NAME);
		}

		protected void processAction(TGActionContext context) {
			TestRecordStart test = TestRecordStart.this;
			test.log.add("records from " + context.getAttribute(TGRecordAction.ATTRIBUTE_START) + " on" + test.armed());
			Map<TGTrack, Integer> firstTakes = new LinkedHashMap<TGTrack, Integer>();
			test.session.getArmedTracks(test.fixture.song).forEach(track -> {
				firstTakes.put(track, track.getNextTakeNumber());
				test.record(track, test.takes);
			});
			context.setAttribute(TGRecordAction.ATTRIBUTE_TAKES, test.takes * firstTakes.size());
			context.setAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES, firstTakes);
		}
	}

	private final class Scoring extends TGActionBase {
		Scoring(TGContext context) {
			super(context, TGScoreRecordingAction.NAME);
		}

		protected void processAction(TGActionContext context) {
			Map<TGTrack, Integer> firstTakes = context.getAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES);
			TestRecordStart.this.log.add("scores " + firstTakes.entrySet().stream().map(first -> first.getKey().getNumber() + " from " + first.getValue()).collect(Collectors.joining(", ")));
		}
	}

	// the armed tracks, each with its input channel: " 2:1"
	private String armed() {
		return this.session.getArmedTracks(this.fixture.song).stream().map(track -> " " + track.getNumber() + ":" + this.input(track)).collect(Collectors.joining());
	}

	private int input(TGTrack track) {
		return this.fixture.songManager.getChannel(this.fixture.song, track.getChannelId()).getAudioInput().getChannel(0);
	}

	// takes on the track over the whole song, as a recording leaves them
	private void record(TGTrack track, int takes) {
		TGTimeline timeline = new TGTimeline(this.fixture.song, TGSongTime.play(this.fixture.song, new MidiPlayerMode(), TGDuration.QUARTER_TIME, Long.MAX_VALUE, 1), 44100);
		for (int take = 0; take < takes; take++) {
			TGTakes.record(track, new float[][] {new float[44100 * 2]}, timeline, 0, timeline.count() - 1, 0L);
		}
	}

	private TGTrack audioTrack(int channel) {
		return this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(channel));
	}

	private void finish() {
		this.threads.run();
	}

	// what happened, then how many tracks the song has
	private String told() {
		return String.join(", ", this.log) + " | " + this.fixture.song.countTracks() + " tracks";
	}

	private String press() {
		this.start.press(960);
		this.finish();
		return this.told();
	}

	@Test
	void theFirstTimeItAsksWhichInputThenAddsATrackOnItAndRecords() {
		String asked = this.press();
		this.answer.accept(2);
		this.finish();
		assertEquals("asks Scarlett x2 | 1 tracks / asks Scarlett x2, records from 960 on 2:2, shows take 1 of 2, scores 2 from 1 | 2 tracks", asked + " / " + this.told());
	}

	@Test
	void anInputNotChosenRecordsNothing() {
		this.press();
		assertEquals("asks Scarlett x2, asks Scarlett x2 | 1 tracks", this.press());
	}

	@Test
	void theInputRememberedForTheDeviceIsNotAskedAgain() {
		new TGRecordInputs(this.fixture.context).set("Scarlett", 2);
		assertEquals("records from 960 on 2:2, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	// recorded from the input answered; then the song is as another one without an audio track
	private void recordFrom(int input) {
		this.press();
		this.answer.accept(input);
		this.finish();
		this.fixture.songManager.removeTrack(this.fixture.song, this.fixture.song.getTrack(1));
		this.log.clear();
	}

	@Test
	void theInputChosenIsNotAskedAgainInAnotherSong() {
		this.recordFrom(2);
		assertEquals("records from 960 on 2:2, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	// back on the first device after choosing on another
	@Test
	void eachDevicesInputIsAskedOnce() {
		this.recordFrom(2);
		this.device = "Headset";
		this.recordFrom(1);
		this.device = "Scarlett";
		assertEquals("records from 960 on 2:2, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	@Test
	void anotherDeviceOrOneWithFewerInputsIsAsked() {
		new TGRecordInputs(this.fixture.context).set("Scarlett", 3);
		this.press();
		this.device = "Headset";
		this.channels = 4;
		assertEquals("asks Scarlett x2, asks Headset x4 | 1 tracks", this.press());
	}

	@Test
	void aDeviceWithOneInputIsNotAsked() {
		this.channels = 1;
		assertEquals("records from 960 on 2:1, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	@Test
	void theSongsAudioTrackIsArmedWithItsOwnInput() {
		this.audioTrack(2);
		assertEquals("records from 960 on 2:2, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	// what follows needs a track armed, but is no recording: a practice session that records
	private String armFor() {
		this.start.withATrack(() -> this.log.add("goes on with" + this.armed()));
		this.finish();
		return this.told();
	}

	@Test
	void withATrackTheSongsAudioTrackIsArmedThenItGoesOn() {
		this.audioTrack(2);
		assertEquals("goes on with 2:2 | 2 tracks", this.armFor());
	}

	@Test
	void withATrackOneIsAddedOnTheInputChosenThenItGoesOn() {
		String asked = this.armFor();
		this.answer.accept(2);
		this.finish();
		assertEquals("asks Scarlett x2 | 1 tracks / asks Scarlett x2, goes on with 2:2 | 2 tracks", asked + " / " + this.told());
	}

	@Test
	void withATrackThatCannotBeAddedItDoesNotGoOn() {
		this.channels = 1;
		TGActionManager.getInstance(this.fixture.context).addInterceptor((id, context) -> TGAddRecordTrackAction.NAME.equals(id));
		assertEquals(" | 1 tracks", this.armFor());
	}

	@Test
	void anArmedTrackIsLeftAsItIs() {
		this.audioTrack(1);
		this.session.arm(this.audioTrack(2));
		assertEquals("records from 960 on 3:2, shows take 1 of 3, scores 3 from 1 | 3 tracks", this.press());
	}

	@Test
	void aRecordingWithoutATakeLeavesNoTrackItAdded() {
		this.takes = 0;
		this.press();
		this.answer.accept(2);
		this.finish();
		assertEquals("asks Scarlett x2, records from 960 on 2:2 | 1 tracks", this.told());
	}

	// Play looped, each pass a take. A recording without one keeps the song's own audio track, and shows no older take
	@Test
	void ofSeveralTakesTheNewestIsShownAndOfNoneNone() {
		this.takes = 3;
		this.record(this.audioTrack(1), 2);
		this.press();
		this.takes = 0;
		assertEquals("records from 960 on 2:1, shows take 5 of 2, scores 2 from 3, records from 960 on 2:1, scores 2 from 6 | 2 tracks", this.press());
	}

	@Test
	void ofSeveralArmedTracksTheFirstIsShown() {
		List.of(1, 2).forEach(channel -> this.session.arm(this.audioTrack(channel)));
		assertEquals("records from 960 on 2:1 3:2, shows take 1 of 2, scores 2 from 1, 3 from 1 | 3 tracks", this.press());
	}

	// the action refused in the end (the device gone meanwhile): it says nothing of takes
	@Test
	void aRecordingThatDidNotRunShowsNothing() {
		this.audioTrack(1);
		this.fixture.map(new TGActionBase(this.fixture.context, TGRecordAction.NAME) {
			protected void processAction(TGActionContext context) {
				TestRecordStart.this.log.add("records nothing");
			}
		}, new TGScoreRecordingAction(this.fixture.context));
		assertEquals("records nothing | 2 tracks", this.press());
	}

	// a track that could not be added is not recorded on, nor undone: the last edit before stays
	@Test
	void whenTheTrackIsNotAddedNothingIsRecordedNorUndone() {
		this.takes = 0;
		this.channels = 1;
		TGUndoableAddTrackController undoable = new TGUndoableAddTrackController();
		TGActionContext edit = TGActionManager.getInstance(this.fixture.context).createActionContext();
		TGUndoableEdit started = undoable.startUndoable(this.fixture.context, edit);
		edit.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, this.fixture.songManager.addTrack(this.fixture.song));
		TGUndoableManager.getInstance(this.fixture.context).addEdit(undoable.endUndoable(this.fixture.context, edit, started));
		this.fixture.map(new TGAddRecordTrackAction(this.fixture.context) {
			protected void processAction(TGActionContext context) {
				TestRecordStart.this.log.add("adds nothing");
			}
		});
		assertEquals("adds nothing | 2 tracks", this.press());
	}

	@Test
	void pressedAgainBeforeItEndsItRecordsOnce() {
		this.audioTrack(1);
		this.start.press(960);
		this.start.press(1920);
		String once = this.press();
		assertEquals("records from 960 on 2:1, shows take 1 of 2, scores 2 from 1 | 2 tracks", once);
		this.log.clear();
		assertEquals("records from 960 on 2:1, shows take 2 of 2, scores 2 from 2 | 2 tracks", this.press());
	}

	// the amplifier switched on after TuxGuitar started
	@Test
	void devicesAreLookedForBeforeItIsRefused() {
		this.audioTrack(1);
		TGRecordConditions found = this.conditions;
		this.conditions = new TGRecordConditions(null, false, true, OptionalInt.empty(), Optional.of("Spark"));
		this.looks = () -> this.conditions = found;
		assertEquals("records from 960 on 2:1, shows take 1 of 2, scores 2 from 1 | 2 tracks", this.press());
	}

	private String looking(TGRecordConditions lacking) {
		this.conditions = lacking;
		this.looks = () -> this.log.add("looks");
		this.log.clear();
		return this.press();
	}

	// looking stops what plays: not for a press refused for another reason, nor for one that lacks nothing
	@Test
	void devicesAreLookedForOnlyWhenOneIsMissing() {
		this.audioTrack(1);
		String records = this.looking(this.conditions);
		String practising = this.looking(new TGRecordConditions("Click-Up", false, true, OptionalInt.empty(), Optional.of("Spark")));
		String port = this.looking(new TGRecordConditions(null, false, false, OptionalInt.empty(), Optional.of("Spark")));
		String input = this.looking(new TGRecordConditions(null, false, true, OptionalInt.of(2), Optional.of("Spark")));
		String device = this.looking(new TGRecordConditions(null, false, true, OptionalInt.empty(), Optional.empty()));
		assertEquals("records from 960 on 2:1, shows take 1 of 2, scores 2 from 1 | 2 tracks /  | 2 tracks /  | 2 tracks / looks | 2 tracks / looks | 2 tracks",
			String.join(" / ", records, practising, port, input, device));
	}

	// refused, nothing is asked or set up, and the status line says why
	@Test
	void refusedItSetsNothingUpAndSaysWhy() {
		this.conditions = new TGRecordConditions(null, false, true, OptionalInt.empty(), Optional.empty());
		this.session.setDevice(null);
		String told = TuxGuitarMessages.english(() -> {
			String pressed = this.press();
			return pressed + " | " + TGStatusHint.getInstance(this.fixture.context).getText();
		});
		assertEquals(" | 1 tracks | Choose an audio device to record", told);
	}
}
