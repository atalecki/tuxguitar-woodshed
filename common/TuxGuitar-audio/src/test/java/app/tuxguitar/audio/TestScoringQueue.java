package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.audio.action.TGKeepTakeScoresAction;
import app.tuxguitar.audio.scoring.TGComputer;
import app.tuxguitar.audio.scoring.TGDetectorInstall;
import app.tuxguitar.audio.scoring.TGDetectorPins;
import app.tuxguitar.audio.scoring.TGPlayedNote;
import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGScoringPreset;
import app.tuxguitar.audio.scoring.TGScoringSettings;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;

/**
 * Where takes are scored (README, Scoring in the background): turning scoring on and starting it are worked by the
 * worker and answered where the song is edited; a job's results are kept there, the progress then reading the take
 * kept last, which is shown; a refusal found while hearing reads in the progress and keeps nothing. Here the worker runs
 * at once and the song's thread is a list run by hand. Track 1 has an F#4 quarter on beat 2 of measure 1.
 */
public class TestScoringQueue {

	{
		TuxGuitarMessages.speak(Map.of());
	}

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGScoringQueue queue = TGScoringQueue.getInstance(fixture.context);
	private final TGTakeScoring scoring = TGTakeScoring.getInstance(fixture.context);
	private final List<Runnable> songThread = new ArrayList<Runnable>();
	private final List<String> told = new ArrayList<String>();

	public TestScoringQueue() {
		fixture.map(new TGKeepTakeScoresAction(fixture.context));
		queue.setSongThread(songThread::add);
		scoring.setDetector((samples, rate) -> Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600})));
	}

	private void runTheSongThread() {
		new ArrayList<Runnable>(songThread).forEach(Runnable::run);
		songThread.clear();
	}

	@Test
	public void turningOnIsAnsweredWhereTheSongIsEditedWithTheRefusalIfAny() {
		queue.turnOn(refusal -> told.add(String.valueOf(refusal)));
		assertTrue(scoring.isOn());
		assertEquals(new ArrayList<String>(), told);
		runTheSongThread();
		assertEquals(Arrays.asList("null"), told);
		scoring.turnOff();
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		queue.turnOn(refusal -> told.add(String.valueOf(refusal)));
		runTheSongThread();
		assertEquals("The note detector is not available on this computer.", told.get(1));
		assertFalse(scoring.isOn());
	}

	// for what needs the note detector but not scoring my takes: a practice session that records
	@Test
	public void preparingTheDetectorIsAnsweredWhereTheSongIsEditedAndTurnsNothingOn() {
		queue.prepareDetector(() -> told.add("ready"), told::add);
		String before = told.toString();
		runTheSongThread();
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		queue.prepareDetector(() -> told.add("ready"), told::add);
		runTheSongThread();
		assertEquals("[] [ready, The note detector is not available on this computer.] false", before + " " + told + " " + scoring.isOn());
	}

	@Test
	public void aDeclinedDownloadIsAnsweredWithNothing() throws java.io.IOException {
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		scoring.setInstall(new TGDetectorInstall(TGDetectorPins.PRODUCTION, java.nio.file.Files.createTempDirectory("none-"), null));
		scoring.setOffer(offer -> {
			told.add("offered");
			return false;
		});
		queue.prepareDetector(() -> told.add("ready"), told::add);
		runTheSongThread();
		assertEquals("[offered]", told.toString());
	}

	@Test
	public void startingTakesTheSettingsThenTellsWhereTheSongIsEdited() {
		queue.start(new TGScoringSettings(true, TGScoringPreset.STRICT), () -> told.add("started"));
		assertEquals("true STRICT", scoring.isOn() + " " + scoring.getPreset());
		assertEquals(new ArrayList<String>(), told);
		runTheSongThread();
		assertEquals(Arrays.asList("started"), told);
	}

	@Test
	public void aRefusalWhileHearingReadsInTheProgressAndKeepsNothing() {
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		queue.submit(new ArrayList<>());
		assertEquals("Not scored: The note detector is not available on this computer.", queue.getProgress());
		assertEquals(new ArrayList<Runnable>(), songThread);
	}

	// a session's job: a refusal while hearing reads in the progress and is told failed where the song is edited, with
	// its reason; nothing is given
	@Test
	public void aSessionsJobRefusedIsToldFailedWhereTheSongIsEdited() {
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		queue.submit(new ArrayList<>(), results -> told.add("scored"), told::add);
		String before = String.valueOf(told);
		runTheSongThread();
		assertEquals("[] [The note detector is not available on this computer.] Not scored: The note detector is not available on this computer.",
			before + " " + told + " " + queue.getProgress());
	}

	@Test
	public void theTakeKeptLastIsShownAndReadsInTheProgress() throws Exception {
		TGTrack audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(0));
		quarter();
		TGTake first = this.record();
		TGTake second = this.record();
		List<TGScoredTake> shown = new ArrayList<TGScoredTake>();
		queue.setShown(shown::add);
		queue.submit(Arrays.asList(scoring.prepare(audio, first, fixture.song.getTrack(0)), scoring.prepare(audio, second, fixture.song.getTrack(0))));
		assertEquals("Scoring take 2… 50%", queue.getProgress());
		assertNull(audio.getTakeScore(second));
		runTheSongThread();
		assertEquals("Scored take 2: 100", queue.getProgress());
		assertSame(second, shown.get(0).getTake());
		assertEquals(1, shown.size());
		assertTrue(audio.getTakeScore(first) != null && audio.getTakeScore(second) != null);
	}

	@Test
	public void aJobThatKeptNothingSaysNothingAndShowsNothing() throws Exception {
		TGTrack audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(0));
		quarter();
		TGTake take = this.record();
		List<TGScoredTake> shown = new ArrayList<TGScoredTake>();
		queue.setShown(shown::add);
		queue.submit(Arrays.asList(scoring.prepare(audio, take, fixture.song.getTrack(0))));
		TGTakes.delete(audio, take);
		runTheSongThread();
		assertEquals("", queue.getProgress());
		assertEquals(new ArrayList<TGScoredTake>(), shown);
	}

	// a result that is kept leaves its scored measures in the song's practice history, as TuxGuitar's journal keeps it;
	// until it is kept, and for a take deleted meanwhile, nothing is left
	@Test
	public void theResultsKeptLeaveTheirScoredMeasuresInThePracticeHistory(@TempDir Path folder) throws Exception {
		TGPracticeJournal journal = TGPracticeJournal.getInstance(fixture.context);
		journal.setStore(TGPracticeHistoryLog.inConfigDir(folder.toString()));
		TGTrack audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(0));
		quarter();
		TGTake first = this.record();
		TGTake second = this.record();
		queue.submit(Arrays.asList(scoring.prepare(audio, first, fixture.song.getTrack(0)), scoring.prepare(audio, second, fixture.song.getTrack(0))));
		TGTakes.delete(audio, first);
		assertTrue(journal.read(fixture.song).isEmpty());

		runTheSongThread();

		assertEquals("[m1 100 at 100%, track 1, Normal, tab " + TGTabDigest.of(fixture.song).of(1, 1) + ", when " + audio.getTakeScore(second).getScoredAt() + "]",
			journal.read(fixture.song).getScored().toString());
	}

	// an F#4 quarter (string 1, fret 2) on beat 2 of measure 1 of track 1
	private void quarter() {
		TGMeasure measure = fixture.song.getTrack(0).getMeasure(0);
		TGBeat beat = fixture.songManager.getFactory().newBeat();
		beat.setPreciseStart(TGDuration.toPreciseTime(measure.getStart() + TGDuration.QUARTER_TIME));
		beat.getVoice(0).setEmpty(false);
		fixture.songManager.getMeasureManager().addBeat(measure, beat);
		TGNote note = fixture.songManager.getFactory().newNote();
		note.setString(1);
		note.setValue(2);
		beat.getVoice(0).addNote(note);
	}

	// a silent take of measure 1 on the audio track (track 2), at 44100 Hz
	private TGTake record() {
		TGTrack audio = fixture.song.getTrack(1);
		long stop = (fixture.song.countMeasureHeaders() > 1 ? fixture.song.getMeasureHeader(1).getStart() : Long.MAX_VALUE);
		TGTimeline timeline = new TGTimeline(fixture.song, TGSongTime.play(fixture.song, new MidiPlayerMode(), fixture.song.getMeasureHeader(0).getStart(), stop, 1), 44100);
		return TGTakes.record(audio, new float[][] {new float[44100 * 2]}, timeline, 0, timeline.count() - 1, 0L);
	}
}
