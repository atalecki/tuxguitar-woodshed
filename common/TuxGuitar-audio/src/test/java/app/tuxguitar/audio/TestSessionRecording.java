package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.action.TGPractiseAction;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTrack;

/**
 * The last score a session that records tells the app (TGSessionRecording, TGPracticeUnderWay): its passes' scores are
 * its own, so a pass scored late, once another session has begun, is not that session's last score. Headless: the song
 * has 2 measures, a note in measure 1 of its guitar track (track 1, the tab track), an armed audio track on a silent
 * device; the note detector hears nothing (a pass scores 0); scoring waits until the test runs it.
 */
public class TestSessionRecording {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGAudioSession session = TGAudioSession.getInstance(fixture.context);
	private final TGPracticeUnderWay underWay = TGPracticeUnderWay.getInstance(fixture.context);
	private final List<Runnable> scoring = new ArrayList<Runnable>();
	private final TGTrack audio;
	private final TGPracticeSession practice;

	public TestSessionRecording() throws TGPracticeRefusal {
		fixture.measureCount(2);
		fixture.note(fixture.beat(fixture.song.getTrack(0).getMeasure(0), 0), 1, 0);
		audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(1));
		session.setDevice(new SilentDevice());
		TGTakeScoring.getInstance(fixture.context).setDetector((samples, sampleRate) -> new ArrayList<>());
		TGScoringQueue.getInstance(fixture.context).setWorker(scoring::add);
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setPool(1, 1);
		settings.setTurns(1);
		practice = TGPracticeSession.start(settings, fixture.song);
	}

	private TGPracticeCourse course() {
		return practice.course(1, header -> 0);
	}

	// a session of one turn of measure 1 recorded, its pass scored once another session has begun or not
	private String lastScore(boolean anotherBegins) {
		TGPracticeCourse course = course();
		underWay.begin(course);
		TGSessionRecording recording = new TGSessionRecording(fixture.context, fixture.songManager, fixture.song, fixture.song.getTrack(0));
		recording.follows(course);
		recording.record(session, List.of(audio), TGPractiseAction.timeline(fixture.context, fixture.song, practice, 1), 0);
		if (anotherBegins) {
			underWay.begin(course());
		}
		scoring.forEach(Runnable::run);
		scoring.clear();
		return underWay.getLastScore().map(score -> score.getPlan().getFirstMeasure() + ": " + score.getScore()).orElse("none");
	}

	// scored while its session is the one begun last, a pass's score is the last; scored once another has begun, not
	@Test
	public void aPassScoredAfterAnotherSessionHasBegunIsNotItsLastScore() {
		assertEquals("1: 0 / none", lastScore(false) + " / " + lastScore(true));
	}
}
