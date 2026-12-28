package app.tuxguitar.song.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;

/**
 * The id a song's practice history is kept under: none for a new song, and a copy of a song is that song still, with
 * its id (or without one).
 */
public class TestSongProgressId {

	private final TGFactory factory = new TGFactory();

	@Test
	public void aNewSongHasNoProgressId() {
		assertNull(factory.newSong().getProgressId());
	}

	@Test
	public void aCopyKeepsTheProgressId() {
		TGSong song = factory.newSong();
		song.setProgressId("carried-1");

		assertEquals("carried-1", song.clone(factory).getProgressId());
	}

	@Test
	public void copyingASongWithoutAnIdTakesTheIdAway() {
		TGSong song = factory.newSong();
		song.setProgressId("carried-1");

		song.copyFrom(factory, factory.newSong());

		assertNull(song.getProgressId());
	}
}
