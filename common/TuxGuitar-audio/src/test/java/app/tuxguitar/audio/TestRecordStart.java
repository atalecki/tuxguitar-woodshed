package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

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
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Record, pressed, on a song of one guitar track: what it sets up before it records, and what it leaves. The recording
 * itself is a double that notes where it starts and the armed tracks with their input channel ("records from 960 on 2:1"
 * is track 2, input channel 1), and makes as many takes as the test says; what is scored is noted too. The device is
 * "Scarlett", with two inputs unless the test says otherwise.
 */
class TestRecordStart {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGAudioSession session = TGAudioSession.getInstance(this.fixture.context);
	private final List<String> log = new ArrayList<String>();
	private final List<Runnable> threads = new ArrayList<Runnable>();
	private TGRecordConditions conditions = new TGRecordConditions(null, false, true, true, true);
	private String device = "Scarlett";
	private int channels = 2;
	private int takes = 1;
	private IntConsumer answer;
	private final TGRecordStart start = new TGRecordStart(this.fixture.context, () -> this.conditions, () -> this.device, this.threads::add);

	TestRecordStart() {
		TGContext context = this.fixture.context;
		this.session.setDevice(new SilentDevice() {
			public int getInputChannels() {
				return TestRecordStart.this.channels;
			}
		});
		TGActionManager.getInstance(context).setActionContextFactory(this::newContext);
		this.fixture.map(new UndoableAdd(context), new TGArmTrackAction(context), new TGUndoAction(context), new TGRemoveTrackAction(context), new Recording(context), new Scoring(context));
		this.start.setQuestion((device, channels, chosen) -> {
			this.log.add("asks " + device + " x" + channels);
			this.answer = chosen;
		});
		this.start.setKeeper(input -> this.log.add("keeps " + input.getDevice() + ":" + input.getChannel()));
	}

	private TGActionContext newContext() {
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, this.fixture.songManager);
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, this.fixture.song);
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, this.fixture.song.getTrack(0));
		return context;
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
			StringBuilder on = new StringBuilder();
			test.session.getArmedTracks(test.fixture.song).forEach(track -> on.append(" " + track.getNumber() + ":" + test.input(track)));
			test.log.add("records from " + context.getAttribute(TGRecordAction.ATTRIBUTE_START) + " on" + on);
			context.setAttribute(TGRecordAction.ATTRIBUTE_TAKES, test.takes);
			context.setAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES, Map.of("takes from", 7));
		}
	}

	private final class Scoring extends TGActionBase {
		Scoring(TGContext context) {
			super(context, TGScoreRecordingAction.NAME);
		}

		protected void processAction(TGActionContext context) {
			TestRecordStart.this.log.add("scores " + context.getAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES));
		}
	}

	private int input(TGTrack track) {
		return this.fixture.songManager.getChannel(this.fixture.song, track.getChannelId()).getAudioInput().getChannel(0);
	}

	private TGTrack audioTrack(int channel) {
		return this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(channel));
	}

	private void finish() {
		List<Runnable> started = new ArrayList<Runnable>(this.threads);
		this.threads.clear();
		started.forEach(Runnable::run);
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
		assertEquals("asks Scarlett x2 | 1 tracks / asks Scarlett x2, keeps Scarlett:2, records from 960 on 2:2, scores {takes from=7} | 2 tracks", asked + " / " + this.told());
	}

	@Test
	void anInputNotChosenRecordsNothing() {
		this.press();
		assertEquals("asks Scarlett x2, asks Scarlett x2 | 1 tracks", this.press());
	}

	@Test
	void theInputRememberedForTheDeviceIsNotAskedAgain() {
		this.start.setRemembered(new TGRecordInput("Scarlett", 2));
		assertEquals("records from 960 on 2:2, scores {takes from=7} | 2 tracks", this.press());
	}

	@Test
	void theInputChosenIsNotAskedAgainInAnotherSong() {
		this.press();
		this.answer.accept(2);
		this.finish();
		this.fixture.songManager.removeTrack(this.fixture.song, this.fixture.song.getTrack(1));
		this.log.clear();
		assertEquals("records from 960 on 2:2, scores {takes from=7} | 2 tracks", this.press());
	}

	@Test
	void anotherDeviceOrOneWithFewerInputsIsAsked() {
		this.start.setRemembered(new TGRecordInput("Scarlett", 3));
		this.press();
		this.device = "Headset";
		this.channels = 4;
		assertEquals("asks Scarlett x2, asks Headset x4 | 1 tracks", this.press());
	}

	@Test
	void aDeviceWithOneInputIsNotAsked() {
		assertEquals("records from 960 on 2:1, scores {takes from=7} | 2 tracks", this.pressOnOneInputMaking(1));
	}

	// Record pressed on a device with one input, the recording making so many takes
	private String pressOnOneInputMaking(int takes) {
		this.channels = 1;
		this.takes = takes;
		return this.press();
	}

	@Test
	void theSongsAudioTrackIsArmedWithItsOwnInput() {
		this.audioTrack(2);
		assertEquals("records from 960 on 2:2, scores {takes from=7} | 2 tracks", this.press());
	}

	@Test
	void anArmedTrackIsLeftAsItIs() {
		this.audioTrack(1);
		this.session.arm(this.audioTrack(2));
		assertEquals("records from 960 on 3:2, scores {takes from=7} | 3 tracks", this.press());
	}

	@Test
	void aRecordingWithoutATakeLeavesNoTrackItAdded() {
		assertEquals("records from 960 on 2:1 | 1 tracks", this.pressOnOneInputMaking(0));
	}

	@Test
	void aRecordingWithoutATakeKeepsTheSongsOwnAudioTrack() {
		this.takes = 0;
		this.audioTrack(1);
		assertEquals("records from 960 on 2:1, scores {takes from=7} | 2 tracks", this.press());
	}

	// a track that could not be added is not recorded on, nor undone: the last edit before stays
	@Test
	void whenTheTrackIsNotAddedNothingIsRecordedNorUndone() {
		this.takes = 0;
		this.channels = 1;
		TGUndoableAddTrackController undoable = new TGUndoableAddTrackController();
		TGUndoableEdit started = undoable.startUndoable(this.fixture.context, this.newContext());
		TGActionContext edit = this.newContext();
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
		assertEquals("records from 960 on 2:1, scores {takes from=7} | 2 tracks", once);
		this.log.clear();
		assertEquals("records from 960 on 2:1, scores {takes from=7} | 2 tracks", this.press());
	}

	// refused, nothing is asked or set up, and the status line says why
	@Test
	void refusedItSetsNothingUpAndSaysWhy() {
		this.conditions = new TGRecordConditions(null, false, true, false, false);
		this.session.setDevice(null);
		String told = TuxGuitarMessages.english(() -> {
			String pressed = this.press();
			return pressed + " | " + TGStatusHint.getInstance(this.fixture.context).getText();
		});
		assertEquals(" | 1 tracks | Choose an audio device to record", told);
	}
}
