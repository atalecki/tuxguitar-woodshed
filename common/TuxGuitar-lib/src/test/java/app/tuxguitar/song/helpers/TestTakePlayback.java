package app.tuxguitar.song.helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTakeSegment;

/**
 * Pins TGTakePlayback inside one measure: a clip plays from its start up to, not including, its end, so where a
 * newer take ends inside the measure the older one plays again from that tick.
 *
 * The measure is 4/4 (3840 ticks); it reads back as "tick:take" per segment.
 */
public class TestTakePlayback {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGMeasure measure = song.getTrack(0).getMeasure(0);

	private String playback() {
		return playback(TGTakePlayback.of(measure));
	}

	private static String playback(List<TGTakeSegment> playing) {
		List<String> segments = new ArrayList<String>();
		for (TGTakeSegment segment : playing) {
			segments.add(segment.getStart() + ":" + (segment.getTake() == null ? "none" : segment.getTake().getNumber()));
		}
		return String.join(" ", segments);
	}

	@Test
	public void theOlderTakePlaysAgainWhereTheNewerEnds() {
		measure.addTakeClip(new TGTakeClip(new TGTake(1, new float[0], 44100), 0, 3840, 0, 120));
		measure.addTakeClip(new TGTakeClip(new TGTake(2, new float[0], 44100), 960, 1920, 0, 120));

		assertEquals("0:1 960:2 1920:1", playback());
	}

	// "take:start-end@first sample" of each clip that plays
	private String clips() {
		return clips(TGTakePlayback.clips(measure));
	}

	private static String clips(List<TGTakeClip> playing) {
		List<String> clips = new ArrayList<String>();
		for (TGTakeClip clip : playing) {
			clips.add(clip.getTake().getNumber() + ":" + clip.getStart() + "-" + clip.getEnd() + "@" + clip.getFirstSample());
		}
		return String.join(" ", clips);
	}

	@Test
	public void theClipsThatPlayAreCutWhereAnotherTakeTakesOver() {
		measure.addTakeClip(new TGTakeClip(new TGTake(1, new float[0], 44100), 0, 3840, 0, 120));
		measure.addTakeClip(new TGTakeClip(new TGTake(2, new float[0], 44100), 960, 1920, 500, 120));

		assertEquals("1:0-960@0 2:960-1920@500 1:1920-3840@44100", clips());
	}

	@Test
	public void aMeasureWithoutTakesPlaysNoClip() {
		assertEquals("", clips());
	}

	// a take preferred (as listening to it does) plays where it covers, over the newest and the measure's chosen take;
	// elsewhere the chosen take plays where it covers, then the newest; the measure keeps its chosen take
	@Test
	public void aPreferredTakePlaysWhereItCoversOverTheChosenAndTheNewest() {
		TGTake first = new TGTake(1, new float[0], 44100);
		TGTake second = new TGTake(2, new float[0], 44100);
		TGTake third = new TGTake(3, new float[0], 44100);
		measure.addTakeClip(new TGTakeClip(first, 960, 1920, 0, 120));
		measure.addTakeClip(new TGTakeClip(second, 0, 3840, 0, 120));
		measure.addTakeClip(new TGTakeClip(third, 0, 2880, 0, 120));
		measure.setChosenTake(second);

		assertEquals("0:2 960:1 1920:2 | 1:960-1920@0 | 0:2 | 0:2", playback(TGTakePlayback.of(measure, first)) + " | "
			+ clips(TGTakePlayback.clips(measure, first)).split(" ")[1] + " | " + playback(TGTakePlayback.of(measure, null)) + " | " + playback());
	}

	// a take kept aside plays only where the measure chose it: elsewhere the newest take that is not aside plays there,
	// else none
	@Test
	public void aTakeKeptAsidePlaysOnlyWhereChosen() {
		TGTake first = new TGTake(1, new float[0], 44100);
		TGTake aside = new TGTake(2, new float[0], 44100).aside();
		measure.addTakeClip(new TGTakeClip(first, 0, 1920, 0, 120));
		measure.addTakeClip(new TGTakeClip(aside, 0, 3840, 0, 120));
		String unchosen = playback();
		measure.setChosenTake(aside);

		assertEquals("0:1 1920:none | 0:2", unchosen + " | " + playback());
	}
}
