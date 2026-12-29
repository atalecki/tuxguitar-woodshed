package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.file.TGWriteSongAction;
import app.tuxguitar.io.base.TGFileFormat;
import app.tuxguitar.io.base.TGFileFormatManager;
import app.tuxguitar.io.base.TGSongReader;
import app.tuxguitar.io.base.TGSongReaderHandle;
import app.tuxguitar.io.tg.TGStream;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadHandler;
import app.tuxguitar.thread.TGThreadManager;

/**
 * Saving a song in a format chosen (TGTakesWarning): what is asked before, and what is saved in the end. The save
 * itself is a double that notes its format ("saves Guitar Pro 5", "saves chosen" with none given: TuxGuitar's own). Guitar Pro 5
 * is a format TuxGuitar reads, PDF one it only writes. The song has a guitar track and an audio track.
 */
class TestTakesWarning {

	private static final String SAVE_AS = "save as";
	private static final TGFileFormat GUITAR_PRO = new TGFileFormat("Guitar Pro 5", "application/x-gtp", new String[] {"gp5"});
	private static final TGFileFormat PDF = new TGFileFormat("PDF", "application/pdf", new String[] {"pdf"});

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGTrack audio = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(1));
	private final List<String> log = new ArrayList<String>();
	private final List<Runnable> threads = new ArrayList<Runnable>();
	private Runnable asTuxGuitar;
	private Runnable withoutTakes;
	private final TGTakesWarning warning = TGTakesWarning.install(this.fixture.context, SAVE_AS);

	TestTakesWarning() {
		TGThreadManager.getInstance(this.fixture.context).setThreadHandler(new Threads());
		TGActionManager.getInstance(this.fixture.context).setActionContextFactory(this::newContext);
		TGFileFormatManager.getInstance(this.fixture.context).addReader(new TGSongReader() {
			public TGFileFormat getFileFormat() {
				return GUITAR_PRO;
			}

			public void read(TGSongReaderHandle handle) {
			}
		});
		this.fixture.map(this.saving(SAVE_AS), this.saving("another action"));
	}

	/** Threads that run when the test says so. */
	private final class Threads implements TGThreadHandler {
		public void start(Runnable runnable) {
			TestTakesWarning.this.threads.add(runnable);
		}

		public void start(app.tuxguitar.thread.TGThreadPriority priority, Runnable runnable) {
			this.start(runnable);
		}

		public void loop(app.tuxguitar.thread.TGThreadLoop loop) {
			loop.process();
		}

		public void yield() {
		}

		public void dispose() {
		}

		public Object getThreadId() {
			return Thread.currentThread().getId();
		}
	}

	private TGActionBase saving(String name) {
		return new TGActionBase(this.fixture.context, name) {
			protected void processAction(TGActionContext context) {
				TGFileFormat format = context.getAttribute(TGWriteSongAction.ATTRIBUTE_FORMAT);
				TestTakesWarning.this.log.add("saves " + (format == null ? "chosen" : format.getName()));
			}
		};
	}

	private TGActionContext newContext() {
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, this.fixture.song);
		return context;
	}

	private void asks() {
		this.warning.setQuestion((text, asTuxGuitar, withoutTakes) -> {
			this.log.add("asks");
			this.asTuxGuitar = asTuxGuitar;
			this.withoutTakes = withoutTakes;
		});
	}

	private void take() {
		TGTimeline timeline = new TGTimeline(this.fixture.song, TGSongTime.play(this.fixture.song, new MidiPlayerMode(), TGDuration.QUARTER_TIME, Long.MAX_VALUE, 1), 44100);
		TGTakes.record(this.audio, new float[][] {new float[44100 * 2]}, timeline, 0, timeline.count() - 1, 0L);
	}

	private String save(String action, TGFileFormat format) {
		TGActionContext context = this.newContext();
		context.setAttribute(TGWriteSongAction.ATTRIBUTE_FORMAT, format);
		TGActionManager.getInstance(this.fixture.context).execute(action, context);
		return this.told();
	}

	private String told() {
		return String.join(", ", this.log);
	}

	// what is told after the answer, and once the thread it starts has run
	private String answered(Runnable answer) {
		answer.run();
		String before = this.told();
		this.threads.forEach(Runnable::run);
		this.threads.clear();
		return before + " / " + this.told();
	}

	@Test
	void aSongWithTakesAsksBeforeItIsSavedInAFormatWithoutThem() {
		this.asks();
		this.take();
		assertEquals("asks", this.save(SAVE_AS, GUITAR_PRO));
	}

	// each on a thread of its own: the app runs the save under the song's lock, which the asking thread must not wait
	// for. The next save asks again
	@Test
	void theAnswerSavesInTheFormatChosenOrInTuxGuitars() {
		this.asks();
		this.take();
		this.save(SAVE_AS, GUITAR_PRO);
		String without = this.answered(this.withoutTakes);
		this.log.clear();
		this.save(SAVE_AS, GUITAR_PRO);
		assertEquals("asks / asks, saves Guitar Pro 5 | asks / asks, saves chosen", without + " | " + this.answered(this.asTuxGuitar));
	}

	// TuxGuitar's own format holds the takes. A page to print, a picture or sound: nobody opens it again as the song
	@Test
	void aSaveThatLosesNoTakeOrMakesNoSongIsNotAskedAbout() {
		this.asks();
		String none = this.save(SAVE_AS, GUITAR_PRO);
		this.take();
		this.save(SAVE_AS, TGStream.TG_FORMAT);
		this.save(SAVE_AS, null);
		this.save(SAVE_AS, PDF);
		assertEquals("saves Guitar Pro 5 | saves Guitar Pro 5, saves TuxGuitar 2.0, saves chosen, saves PDF, saves Guitar Pro 5", none + " | " + this.save("another action", GUITAR_PRO));
	}

	// an app without a question saves
	@Test
	void withoutAQuestionItIsSavedWithoutTakes() {
		this.take();
		this.save(SAVE_AS, GUITAR_PRO);
		assertEquals(" / saves Guitar Pro 5", this.answered(() -> {
		}));
	}

	@Test
	void theQuestionSaysWhatIsLeftOut() {
		this.warning.setQuestion((text, asTuxGuitar, withoutTakes) -> this.log.add(text));
		String one = TuxGuitarMessages.english(() -> {
			this.take();
			return this.save(SAVE_AS, GUITAR_PRO);
		});
		this.log.clear();
		String two = TuxGuitarMessages.english(() -> {
			this.take();
			return this.save(SAVE_AS, GUITAR_PRO);
		});
		assertEquals("This song has 1 take, and Guitar Pro 5 files cannot hold takes. Save it as a TuxGuitar file (.tg) to keep it.\n"
			+ "This song has 2 takes, and Guitar Pro 5 files cannot hold takes. Save it as a TuxGuitar file (.tg) to keep them.", one + "\n" + two);
	}
}
