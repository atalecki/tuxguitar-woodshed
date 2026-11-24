package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Scoring my takes and the note detector: turning scoring on goes through the install check (a detector given, the
 * one installed, or the offer to download it), and scoring a take hears it with the detector given, else the one
 * installed, loaded once, offering the download when it is not installed. Small stand-ins on the test site; a song of
 * 2 measures of 4/4 at 120 bpm whose track 1 holds a quarter note (1:0) on beat 1 of measure 1.
 */
public class TestScoringDetector {

	{
		TuxGuitarMessages.speak(Map.of());
	}

	private final DetectorTestSite site;
	private final TGTakeScoring scoring = TGTakeScoring.getInstance(new TGContext());
	// each offer: its text, and whether scoring was on while it was asked
	private final List<String> offered = new ArrayList<String>();
	private boolean accept;
	private int loads;
	private final TGNoteDetector installed = (samples, rate) -> Arrays.asList(new TGPlayedNote(0, 0.49, new double[] {6400}));
	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack audio;

	public TestScoringDetector() throws IOException {
		site = new DetectorTestSite(TestDetectorInstall.SMALL);
		scoring.setInstall(new TGDetectorInstall(site.getPins(), Files.createTempDirectory("note-detector-"), (runtime, model) -> {
			loads++;
			return installed;
		}));
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		scoring.setOffer(offer -> {
			offered.add(offer + " " + (scoring.isOn() ? "on" : "off"));
			return accept;
		});
		songManager.addNewMeasureBeforeEnd(song);
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(0));
		TGBeat beat = songManager.getFactory().newBeat();
		beat.setPreciseStart(TGDuration.toPreciseTime(song.getTrack(0).getMeasure(0).getStart()));
		beat.getVoice(0).setEmpty(false);
		songManager.getMeasureManager().addBeat(song.getTrack(0).getMeasure(0), beat);
		TGNote note = songManager.getFactory().newNote();
		note.setString(1);
		beat.getVoice(0).addNote(note);
	}

	@AfterEach
	public void close() {
		site.close();
	}

	private TGTake record() {
		TGTimeline timeline = new TGTimeline(song, TGSongTime.play(song, new MidiPlayerMode(), song.getMeasureHeader(0).getStart(), Long.MAX_VALUE, 1), 44100);
		return TGTakes.record(audio, new float[][] {new float[44100 * 4]}, timeline, 0, timeline.count() - 1, 0L);
	}

	@Test
	public void withADetectorGivenTurningOnAsksNothing() throws TGScoringRefusal {
		scoring.setDetector(installed);
		scoring.turnOn();
		assertTrue(scoring.isOn());
		assertEquals(new ArrayList<String>(), offered);
	}

	@Test
	public void withoutTheDetectorTurningOnOffersItsDownloadWhileOffAndDecliningLeavesItOff() throws TGScoringRefusal {
		scoring.turnOn();
		assertEquals(Arrays.asList("The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (0.0 MB)? off"), offered);
		assertFalse(scoring.isOn());
		assertEquals(new ArrayList<DetectorTestSite.Request>(), site.getRequests());
	}

	@Test
	public void acceptingInstallsItAndTurnsOnThenItIsInstalledAndNotOfferedAgain() throws TGScoringRefusal {
		accept = true;
		scoring.turnOn();
		assertTrue(scoring.isOn());
		scoring.turnOff();
		assertFalse(scoring.isOn());
		scoring.turnOn();
		assertTrue(scoring.isOn());
		assertEquals(1, offered.size());
		assertEquals(2, site.getRequests().size());
	}

	@Test
	public void aDownloadThatFailsIsRefusedAndLeavesScoringOff() {
		accept = true;
		site.changeAByteOfTheModel();
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, scoring::turnOn);
		assertEquals("The note detector could not be installed: the download is damaged.", refused.getMessage());
		assertFalse(scoring.isOn());
	}

	@Test
	public void scoringATakeHearsItWithTheInstalledDetectorLoadedOnce() throws TGScoringRefusal {
		accept = true;
		TGTake take = record();
		score(take);
		score(take);
		assertEquals(1, loads);
		assertEquals(1, offered.size());
		assertEquals("right", TGScoreReadings.verdict(audio.getTakeScore(take).getVerdicts().get(0)));
	}

	@Test
	public void scoringATakeWithoutTheDetectorDeclinedIsRefused() {
		TGTake take = record();
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> score(take));
		assertEquals("There is no note detector to hear the take with.", refused.getMessage());
		assertEquals(0, loads);
	}

	@Test
	public void aRecordingsTakesWithoutTheDetectorOfferItOnceAndAreLeftUnscoredWhenDeclined() throws TGScoringRefusal {
		scoring.setDetector(installed);
		scoring.turnOn();
		scoring.setDetector(null);
		TGTake first = record();
		TGTake second = record();
		Map<TGTrack, Integer> firstTakes = new LinkedHashMap<TGTrack, Integer>();
		firstTakes.put(audio, 1);
		List<List<TGScoringTask>> given = new ArrayList<List<TGScoringTask>>();
		scoring.scoreRecording(song, firstTakes, given::add);
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> scoring.score(given.get(0), (take, share) -> {
		}));
		assertEquals("There is no note detector to hear the take with.", refused.getMessage());
		assertEquals(1, offered.size());
		assertEquals(2, given.get(0).size());
		assertEquals(null, audio.getTakeScore(first));
		assertEquals(null, audio.getTakeScore(second));
	}

	// the take prepared, scored and its result kept on its track, as the app does it
	private void score(TGTake take) throws TGScoringRefusal {
		scoring.score(java.util.Arrays.asList(scoring.prepare(audio, take, song.getTrack(0))), (scored, share) -> {
		}).forEach(scored -> scored.keepIn(song, TGTrack::setTakeScore));
	}
	@Test
	public void onAComputerTheRuntimeDoesNotRunOnTurningOnIsRefusedAndNothingOffered() {
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		accept = true;
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, scoring::turnOn);
		assertEquals("The note detector is not available on this computer.", refused.getMessage());
		assertFalse(scoring.isOn());
		assertEquals(new ArrayList<String>(), offered);
		assertEquals(new ArrayList<DetectorTestSite.Request>(), site.getRequests());
		TGTake take = record();
		assertEquals(refused.getMessage(), assertThrows(TGScoringRefusal.class, () -> score(take)).getMessage());
	}

	@Test
	public void onAComputerItRunsOnTheOfferIsMade() throws TGScoringRefusal {
		scoring.setComputer(new TGComputer("Mac OS X", "aarch64"));
		scoring.turnOn();
		assertEquals(1, offered.size());
	}
}
