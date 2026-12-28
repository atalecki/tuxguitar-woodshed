package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * The Takes list, the Takes window's buttons and the audio track it shows, as the window reads them. A song of four 4/4
 * measures (3840 ticks each) and an audio track (track 2); takes put by hand, each sample one 44100th of a second.
 */
public class TestTakesList {

	private static final ZoneId UTC = ZoneOffset.UTC;
	// 2026-11-23 10:15 UTC
	private static final long QUARTER_PAST_TEN = 1795428900000L;

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack track;

	public TestTakesList() {
		TuxGuitarMessages.speak(Map.of());
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
		track = songManager.addAudioTrack(song, TGAudioInput.mono(1));
	}

	// a clip of the take in each measure from first to last (from 1), from tick to tick of each
	private void clips(TGTake take, int first, int last, long start, long end) {
		for (int m = first; m <= last; m++) {
			track.getMeasure(m - 1).addTakeClip(new TGTakeClip(take, start, end, 0, 120));
		}
	}

	private List<TGTakesList.Row> rows() {
		return TGTakesList.of(song, track, UTC);
	}

	// a result of notes played right, then notes missed
	private static TGTakeScore scored(int right, int missed) {
		List<TGNoteVerdict> verdicts = new ArrayList<TGNoteVerdict>();
		for (int note = 0; note < right + missed; note++) {
			TGScoredNote scored = new TGScoredNote(1, note * 960L, 1, 0, false, 64, true, false);
			verdicts.add(note < right ? TGNoteVerdict.played(scored, 0, 1, 1, 1) : TGNoteVerdict.missed(scored));
		}
		return new TGTakeScore(1, "Normal", 0, 0, verdicts, List.of(), Map.of());
	}

	@Test
	public void eachTakeNewestFirstWithWhereItIsItsLengthWhenRecordedAndItsScore() {
		clips(new TGTake(1, new float[][] {new float[88200]}, 44100, QUARTER_PAST_TEN), 1, 2, 0, 3840);
		TGTake second = new TGTake(2, new float[] {0f, 0f, 0f}, 44100);
		clips(second, 2, 4, 1920, 3840);
		track.setTakeScore(second, scored(1, 1));

		assertEquals("take 2: m2b3 to m5b1, 0.0 s, score 50; take 1: m1b1 to m3b1, 2.0 s, 2026-11-23 10:15, not scored", TGTakesList.reading(rows()));
	}

	@Test
	public void eachRowSaysItsTakeTheMeasuresItCoversAndWhetherItIsScored() {
		TGTake first = new TGTake(1, new float[1], 44100);
		clips(first, 2, 3, 960, 2880);
		track.setTakeScore(first, scored(1, 0));
		TGTakesList.Row row = rows().get(0);

		assertEquals("take 1, measures 2 to 3, scored | take 1: m2b2 to m3b4, 0.0 s, score 100",
			"take " + row.getNumber() + ", measures " + row.getFirstMeasure() + " to " + row.getLastMeasure() + ", " + (row.isScored() ? "scored" : "not") + " | " + row.getReading());
	}

	@Test
	public void aPositionBetweenBeatsReadsItsShareOfTheBeat() {
		assertEquals("m1b1 m1b2.5 m2b1 m4b4.999 m5b1", String.join(" ", TGTakesList.position(song, 960), TGTakesList.position(song, 960 + 1440),
			TGTakesList.position(song, 960 + 3840), TGTakesList.position(song, 960 + 4 * 3840 - 1), TGTakesList.position(song, 960 + 4 * 3840)));
	}

	@Test
	public void noTrackNoRowsAndARowIsFoundByItsTakesNumber() {
		clips(new TGTake(1, new float[1], 44100), 1, 1, 0, 3840);
		clips(new TGTake(3, new float[1], 44100), 2, 2, 0, 3840);
		List<String> found = new ArrayList<String>();
		for (int number = 1; number <= 3; number++) {
			found.add(String.valueOf(TGTakesList.indexOf(rows(), number)));
		}

		assertEquals("0 rows | 1 -1 0", TGTakesList.of(song, null, UTC).size() + " rows | " + String.join(" ", found));
	}

	@Test
	public void overAnEmptyListTheWindowSaysWhy() {
		String noTakes = TGTakesList.hint(track, rows());
		track.getMeasure(0).addTakeClip(new TGTakeClip(new TGTake(1, new float[1], 44100), 0, 3840, 0, 120));

		assertEquals("This song has no audio track. | This track has no takes. | ", TGTakesList.hint(null, List.of()) + " | " + noTakes + " | " + TGTakesList.hint(track, rows()));
	}

	// each button, for no take chosen, a take not scored, a scored one; while recording; while listening
	@Test
	public void theButtonsThatCanBePressed() {
		TGTake first = new TGTake(1, new float[1], 44100);
		clips(first, 1, 1, 0, 3840);
		TGTakesList.Row notScored = rows().get(0);
		track.setTakeScore(first, scored(1, 0));
		TGTakesList.Row scored = rows().get(0);
		List<String> enabled = new ArrayList<String>();
		for (TGTakeButton button : TGTakeButton.values()) {
			enabled.add(button + " " + bits(button, null, false, false) + bits(button, notScored, false, false) + bits(button, scored, false, false)
				+ bits(button, scored, true, false) + bits(button, null, false, true));
		}

		assertEquals("PLAY_ALONE 01100, PLAY_WITH_THE_SONG 01100, STOP 00001, SHOW_SCORE 00110, USE 01100, DELETE 01100, SCORE 01100", String.join(", ", enabled));
	}

	private static String bits(TGTakeButton button, TGTakesList.Row chosen, boolean recording, boolean listening) {
		return (button.isEnabled(chosen, recording, listening) ? "1" : "0");
	}

	@Test
	public void scoreReadsScoreAgainOnAScoredTakeEveryOtherButtonItsOwnLabel() {
		TGTake first = new TGTake(1, new float[1], 44100);
		clips(first, 1, 1, 0, 3840);
		TGTakesList.Row notScored = rows().get(0);
		track.setTakeScore(first, scored(1, 0));
		TGTakesList.Row scored = rows().get(0);

		assertEquals("audio.takes.score-take audio.takes.score-take audio.takes.score-again audio.takes.delete audio.takes.play-alone",
			String.join(" ", TGTakeButton.SCORE.getLabel(null), TGTakeButton.SCORE.getLabel(notScored), TGTakeButton.SCORE.getLabel(scored),
				TGTakeButton.DELETE.getLabel(scored), TGTakeButton.PLAY_ALONE.getLabel(null)));
	}

	// the first asked for that is an audio track, else the first audio track, else none
	@Test
	public void theAudioTrackShown() {
		TGTrack another = songManager.addAudioTrack(song, TGAudioInput.mono(2));

		assertEquals("3 2 2 2 | 2 3 | null", TGTakesTrack.shown(song, 1, 3, 2).getNumber() + " " + TGTakesTrack.shown(song, 2).getNumber() + " "
			+ TGTakesTrack.shown(song, 1).getNumber() + " " + TGTakesTrack.shown(song).getNumber() + " | " + track.getNumber() + " " + another.getNumber()
			+ " | " + TGTakesTrack.shown(songManager.newSong(), 1));
	}
}
