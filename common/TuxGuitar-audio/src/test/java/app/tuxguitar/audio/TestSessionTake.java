package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * A take a practice session holds, kept in the song when the session ends (TGSessionTake.keepIn): on its audio track,
 * on the measures it was recorded over, wherever they are now; none when one of them is no longer in the song (an
 * edit that removed it ended the session). The song has 4 measures and an audio track (track 2); the take holds
 * measures 2 and 3.
 */
public class TestSessionTake {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack audio;
	private final TGSessionTake take;

	public TestSessionTake() {
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(1));
		TGTake recorded = new TGTake(1, new float[] {0f, 0f}, 44100);
		List<TGMeasureHeader> headers = List.of(song.getMeasureHeader(1), song.getMeasureHeader(2));
		List<TGTakeClip> clips = List.of(new TGTakeClip(recorded, 0, 3840, 0, 120), new TGTakeClip(recorded, 0, 3840, 1, 120));
		TGScoredTake scored = new TGScoredTake(audio.getNumber(), recorded, new TGTakeScore(1, "Normal", 0, 0, List.of(), List.of(), Map.of()), List.of());
		take = new TGSessionTake(audio.getNumber(), recorded, new TGTakePlacement(headers, clips), TGPracticeSpan.measures(headers.get(0), headers.get(1)), null, scored);
	}

	// the numbers of the measures of the audio track holding a clip
	private String clipped() {
		List<Integer> numbers = new ArrayList<Integer>();
		Iterator<TGMeasure> measures = audio.getMeasures();
		while (measures.hasNext()) {
			TGMeasure measure = measures.next();
			if (!measure.getTakeClips().isEmpty()) {
				numbers.add(measure.getNumber());
			}
		}
		return numbers.toString();
	}

	@Test
	public void itIsKeptOnTheMeasuresItWasRecordedOver() {
		assertEquals("true [2, 3]", take.keepIn(song) + " " + clipped());
	}

	// a measure inserted before them: it follows them
	@Test
	public void itFollowsItsMeasuresWhereverTheyAreNow() {
		songManager.addNewMeasure(song, 1);

		assertEquals("true [3, 4]", take.keepIn(song) + " " + clipped());
	}

	@Test
	public void itIsNotKeptOnceOneOfItsMeasuresIsRemoved() {
		songManager.removeMeasure(song, 3);

		assertEquals("false []", take.keepIn(song) + " " + clipped());
	}

	// a result of a take the session does not hold scores none of its takes
	@Test
	public void aResultOfAnotherTakeScoresNone() {
		TGTake other = new TGTake(1, new float[] {0f}, 44100);
		TGScoredTake scored = new TGScoredTake(audio.getNumber(), other, new TGTakeScore(1, "Normal", 0, 0, List.of(), List.of(), Map.of()), List.of());

		assertEquals("false", String.valueOf(new TGSessionTakes().scored(scored).isPresent()));
	}
}
