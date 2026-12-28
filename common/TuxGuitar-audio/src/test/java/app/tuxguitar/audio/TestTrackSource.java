package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * What an armed audio track monitored on Auto sounds in each measure the song plays (TGTrackSource), with a punch range
 * of measures 2 to 3: a recording (Record) records, and so monitors, only inside it; a practice session that records
 * records every pass it plays, and so monitors its input in every measure, the punch range set or not. The song has 4
 * measures of 4/4, played from the first to the end.
 */
public class TestTrackSource {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGAudioSession session = TGAudioSession.getInstance(new TGContext());
	private final TGTrack audio;

	public TestTrackSource() {
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(1));
		session.arm(audio);
		session.setMonitoring(audio, TGMonitoring.AUTO);
		session.setPunchRange(song, new TGPunchRange(2, 3));
	}

	private String sources() {
		long origin = song.getMeasureHeader(0).getStart();
		TGTimeline played = new TGTimeline(song, TGSongTime.play(song, new MidiPlayerMode(), origin, origin + 16 * TGDuration.QUARTER_TIME, 1), 44100);
		return Arrays.toString(TGTrackSource.of(session, song, audio, played, true, true));
	}

	@Test
	public void aRecordingMonitorsTheInputInsideThePunchRangeOnly() {
		session.setRecording(true);

		assertEquals("[TAKES, INPUT, INPUT, TAKES]", sources());
	}

	@Test
	public void aPracticeSessionThatRecordsMonitorsTheInputEverywhereItPlays() {
		session.setPracticeRecording(true);

		assertEquals("[INPUT, INPUT, INPUT, INPUT]", sources());
	}
}
