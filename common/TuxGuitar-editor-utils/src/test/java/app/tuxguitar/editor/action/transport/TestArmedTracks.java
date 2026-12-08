package app.tuxguitar.editor.action.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * TGArmedTracks: how many of a song's tracks are armed to record from, as the audio feature counts them (it gives its
 * count when it installs); without it, none. One per context.
 */
public class TestArmedTracks {

	private final TGSong song = new TGSongManager().newSong();

	@Test
	public void theTracksAreCountedAsTheAudioFeatureCountsThemAndNoneWithoutIt() {
		TGContext context = new TGContext();
		TGArmedTracks.getInstance(context).setCounter(counted -> (counted == song ? 2 : 7));
		assertEquals("2 0", TGArmedTracks.getInstance(context).count(song) + " " + TGArmedTracks.getInstance(new TGContext()).count(song));
	}
}
