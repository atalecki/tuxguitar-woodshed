package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * What listening to a take overrides (TGAudition): the take its track prefers, which tracks the mix hears, and what each
 * track sounds, alone and with the song; NONE overrides nothing. Track 1 has notes, tracks 2 and 3 are audio tracks; the
 * take is take 1 of track 2, over measures 2 and 3.
 */
public class TestAudition {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack notes = song.getTrack(0);
	private final TGTrack audio;
	private final TGTrack other;
	private final TGTake take = new TGTake(1, new float[1], 44100);
	private final TGTrackSource[] usually = {TGTrackSource.INPUT, TGTrackSource.TAKES};

	public TestAudition() {
		for (int m = 1; m < 3; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(1));
		other = songManager.addAudioTrack(song, TGAudioInput.mono(2));
		audio.getMeasure(1).addTakeClip(new TGTakeClip(take, 0, 3840, 0, 120));
		audio.getMeasure(2).addTakeClip(new TGTakeClip(take, 0, 1920, 0, 120));
	}

	// for each track (1, 2, 3): the take it prefers, whether heard when it would be, and when it would not, what it sounds
	private String overrides(TGAudition audition) {
		StringBuilder read = new StringBuilder();
		for (TGTrack track : Arrays.asList(notes, audio, other)) {
			TGTake preferred = audition.preferred(track);
			read.append(" | ").append(preferred == null ? "-" : "take " + preferred.getNumber()).append(" ").append(audition.hears(track, true)).append(" ")
				.append(audition.hears(track, false)).append(" ").append(Arrays.toString(audition.sources(track, usually)));
		}
		return read.substring(3);
	}

	// the take's track plays it, heard even when it would not be; alone nothing else is heard, with the song the other
	// tracks play as usual
	@Test
	public void theTakesTrackPlaysItAloneNothingElseWithTheSongTheRestAsUsual() {
		assertEquals("- false false [SILENCE, SILENCE] | take 1 true true [TAKES, TAKES] | - false false [SILENCE, SILENCE] / "
			+ "- true false [INPUT, TAKES] | take 1 true true [TAKES, TAKES] | - true false [INPUT, TAKES]",
			overrides(TGAudition.of(audio, TGTakes.span(audio, 1), true)) + " / " + overrides(TGAudition.of(audio, TGTakes.span(audio, 1), false)));
	}

	@Test
	public void noneOverridesNothing() {
		assertEquals("- true false [INPUT, TAKES] | - true false [INPUT, TAKES] | - true false [INPUT, TAKES]", overrides(TGAudition.NONE));
	}

	@Test
	public void itKnowsItsTakeTrackMeasuresAndWhetherAlone() {
		TGAudition alone = TGAudition.of(audio, TGTakes.span(audio, 1), true);

		assertEquals("track 2 take 1 measures 2 to 3 alone true", "track " + alone.getTrack().getNumber() + " take " + alone.getTake().getNumber() + " measures "
			+ alone.getFirstMeasure() + " to " + alone.getLastMeasure() + " alone " + alone.isAlone());
	}
}
