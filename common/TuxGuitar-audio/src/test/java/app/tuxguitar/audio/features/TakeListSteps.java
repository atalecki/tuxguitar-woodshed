package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGTakeListening;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTakesList;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGListenToTakeAction;
import app.tuxguitar.audio.action.TGPlayAction;
import app.tuxguitar.audio.undo.TGUndoableOnSuccess;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.undo.impl.track.TGUndoableTrackGenericController;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps of the Takes list and listening to a take (README, Scoring: takes list reading, listening to a take): the list
 * as the app shows it (in this computer's time zone), listening as the app's Takes window asks for it, offline (so it
 * has ended when the step returns), and using a take from the list as the window does.
 */
public class TakeListSteps {

	private final AudioWorld world;
	private final TakeSteps takes;
	private final SavingSteps saving;
	// the list read last
	private String listed;

	public TakeListSteps(AudioWorld world, TakeSteps takes, SavingSteps saving) {
		this.world = world;
		this.takes = takes;
		this.saving = saving;
	}

	private List<TGTakesList.Row> rows(int number) {
		return TGTakesList.of(world.song(), world.track(number), ZoneId.systemDefault());
	}

	@When("I list the takes of track {int}")
	public void list(int number) {
		this.listed = TGTakesList.reading(rows(number));
	}

	@Then("the list reads {string}")
	public void theListReads(String expected) {
		assertEquals(expected, this.listed);
	}

	@Then("the list of track {int}'s takes reads {string}")
	public void theListOfTakesReads(int number, String expected) {
		list(number);
		theListReads(expected);
	}

	// a take put on the track as TuxGuitar records it, saved, the file's take nodes then without when they were recorded
	// (as a TuxGuitar that did not keep it wrote them), and opened again
	@Given("a song saved before takes kept when they were recorded, with one take on track {int}")
	public void savedBeforeTheTimeWasKept(int number) throws IOException {
		takes.hasATake(number, "a 440 Hz tone", SongPosition.parse("measure 1 beat 1"), SongPosition.parse("measure 3 beat 1"));
		saving.save();
		world.open(withoutRecordedTimes(world.saved()));
	}

	// the file with the recordedAt attribute of every take node left out, every other entry as it was
	private static byte[] withoutRecordedTimes(byte[] file) throws IOException {
		ByteArrayOutputStream older = new ByteArrayOutputStream();
		try (ZipInputStream saved = new ZipInputStream(new ByteArrayInputStream(file)); ZipOutputStream zip = new ZipOutputStream(older)) {
			for (ZipEntry entry = saved.getNextEntry(); entry != null; entry = saved.getNextEntry()) {
				zip.putNextEntry(new ZipEntry(entry.getName()));
				zip.write(withoutRecordedTimes(entry.getName(), saved.readAllBytes()));
			}
		}
		return older.toByteArray();
	}

	private static byte[] withoutRecordedTimes(String name, byte[] held) {
		String content = new String(held, StandardCharsets.UTF_8);
		assertTrue(!name.equals("content.xml") || content.contains("recordedAt=\""), "the saved file keeps when takes were recorded");
		return (name.equals("content.xml") ? content.replaceAll(" recordedAt=\"\\d+\"", "").getBytes(StandardCharsets.UTF_8) : held);
	}

	// as the Takes window asks: the take of the track, alone or with the song; the caret (the player's position and the
	// position Play would start from) wherever it is
	@When("^I listen to take (\\d+) of track (\\d+) (alone|with the song)$")
	public void listen(int take, int number, String how) {
		listen(take, number, how.equals("alone"), null);
	}

	@Given("I have listened to take {int} of track {int} alone")
	public void haveListened(int take, int number) {
		listen(take, number, "alone");
		assertTrue(world.succeeded());
		assertFalse(TGTakeListening.getInstance(world.fixture().context).isListening(), "listening ended at the take's end");
	}

	// stopped there: the samples played from the take's first measure up to that position
	@Given("I have listened to take {int} of track {int} alone and stopped at {position}")
	public void haveListenedAndStopped(int take, int number, SongPosition stop) {
		long start = world.song().getMeasureHeader(TGTakes.span(world.track(number), take).getFirstMeasure() - 1).getStart();
		TGTimeline played = new TGTimeline(world.song(), TGSongTime.play(world.song(), new MidiPlayerMode(), start, stop.tick(world.song()), 1), world.device().getSampleRate());
		listen(take, number, true, played.length());
		assertTrue(world.succeeded());
	}

	private void listen(int take, int number, Boolean alone, Long stopSample) {
		world.rememberUndoHistory();
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, world.track(number));
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, take);
		world.fixture().actionContext.setAttribute(TGListenToTakeAction.ATTRIBUTE_ALONE, alone);
		world.fixture().actionContext.setAttribute(TGPlayAction.ATTRIBUTE_STOP_SAMPLE, stopSample);
		world.playAlong(0, Long.MAX_VALUE, 1);
		world.execute(new TGListenToTakeAction(world.fixture().context));
	}

	// the caret there: the player's position, and where Play would start from
	@Given("the caret is on measure {int}")
	public void theCaretIsOn(int measure) {
		long tick = world.song().getMeasureHeader(measure - 1).getStart();
		MidiPlayer.getInstance(world.fixture().context).setTickPosition(tick);
		world.fixture().actionContext.setAttribute(TGPlayAction.ATTRIBUTE_START, tick);
		world.fixture().actionContext.setAttribute(TGPlayAction.ATTRIBUTE_STOP, tick);
	}

	// the first measure the song played, from where it started; the end of the last, where it stopped
	@Then("the song plays from {position} and stops at {position}")
	public void playsFromAndStopsAt(SongPosition from, SongPosition to) {
		TGTimeline timeline = PlaySteps.heard(world).timeline();
		long first = timeline.get(0).getHeader().getStart() + timeline.get(0).getFrom();
		long last = timeline.get(timeline.count() - 1).getHeader().getStart() + timeline.get(timeline.count() - 1).getTo();
		assertEquals(Positions.read(world.song(), from.tick(world.song())) + " to " + Positions.read(world.song(), to.tick(world.song())),
			Positions.read(world.song(), first) + " to " + Positions.read(world.song(), last));
	}

	// as the Takes window's Use This Take: chosen for the measures the take covers
	@When("I use take {int} of track {int}")
	public void use(int take, int number) {
		TGTakesList.Row row = rows(number).get(TGTakesList.indexOf(rows(number), take));
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, world.track(number));
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, take);
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_FIRST_MEASURE, row.getFirstMeasure());
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_LAST_MEASURE, row.getLastMeasure());
		world.executeUndoable(new TGChooseTakeAction(world.fixture().context), new TGUndoableOnSuccess(new TGUndoableTrackGenericController()));
	}
}
