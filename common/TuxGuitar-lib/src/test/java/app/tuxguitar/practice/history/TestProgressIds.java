package app.tuxguitar.practice.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.net.URI;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGSong;

/**
 * The id a song's practice history is kept under: the id the song carries; else, for a song opened from a file, one
 * worked out from where the file is, the same each time; else none until its history gets its first entry, which
 * gives it a new one. Once decided the song carries it, so that saving writes it.
 */
public class TestProgressIds {

	private static final URI LICKS = URI.create("file:///C:/songs/licks.gp5");

	private final TGFactory factory = new TGFactory();

	private TGSong song(String carried) {
		TGSong song = this.factory.newSong();
		song.setProgressId(carried);
		return song;
	}

	@Test
	public void anIdIsLettersDigitsAndHyphensUpToSixtyFour() {
		assertTrue(TGProgressIds.isId("a"));
		assertTrue(TGProgressIds.isId(HistoryEntries.times("aZ09-", 12) + "abcd"));
		assertTrue(TGProgressIds.isId("3f2c1a9e-0b7d-4c1e-9a53-7d1f0c2b4e6a"));
		for (String text : new String[] {"", HistoryEntries.times("a", 65), "a.b", "a/b", "a\\b", "..", "a b", "a_b", "é", "a\n"}) {
			assertFalse(TGProgressIds.isId(text), text);
		}
		assertFalse(TGProgressIds.isId(null));
	}

	@Test
	public void theIdASongCarriesIsItsId() {
		assertEquals(Optional.of("carried-1"), TGProgressIds.find(song("carried-1"), LICKS));
		assertEquals(Optional.of("carried-1"), TGProgressIds.find(song("carried-1"), null));
		assertEquals("carried-1", TGProgressIds.decide(song("carried-1"), LICKS));
	}

	// a file that holds no id is known by where it is: the same id each time, another for another place. The id is
	// pinned (the first 16 bytes of the SHA-256 of the place, as written and without its case): were it worked out another way, histories would be lost
	@Test
	public void aSongWithoutAnIdIsKnownByWhereItsFileIs() {
		String id = TGProgressIds.find(song(null), LICKS).get();

		assertEquals("at-722e9114798aef4933462a976b64601f", TGProgressIds.find(song(null), LICKS, false).get());
		assertEquals("at-1fe07edd0be1a4a027eb56b4bc3f9fa1", TGProgressIds.find(song(null), LICKS, true).get());
		assertTrue(TGProgressIds.isId(id));
		assertEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("file:///C:/songs/licks.gp5")));
		assertEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("file:///C:/songs/tabs/../licks.gp5")));
		assertEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("file:/C:/songs/licks.gp5")));
		assertNotEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("file:///C:/songs/licks2.gp5")));
		assertNotEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("file://server/C:/songs/licks.gp5")));
		assertNotEquals(Optional.of(id), TGProgressIds.find(song(null), URI.create("http:///C:/songs/licks.gp5")));
	}

	// a place that is no path is known as it is written
	@Test
	public void aPlaceWithoutAPathIsKnownAsItIsWritten() {
		Optional<String> id = TGProgressIds.find(song(null), URI.create("urn:song:licks"));

		assertEquals(Optional.of("at-9392f6fd6ecd5c4262053dd7b4c302de"), id);
		assertNotEquals(id, TGProgressIds.find(song(null), URI.create("urn:song:other")));
	}

	// finding an id is no change to the song: one whose history has no entry is saved without an id
	@Test
	public void findingAnIdLeavesTheSongWithoutOne() {
		TGSong song = song(null);

		TGProgressIds.find(song, LICKS);

		assertNull(song.getProgressId());
	}

	@Test
	public void aSongWithoutAnIdOrAFileHasNoneYet() {
		assertEquals(Optional.empty(), TGProgressIds.find(song(null), null));
	}

	// deciding is for the first entry of a history: the song carries the id from then on, wherever its file goes
	@Test
	public void decidingGivesTheSongTheIdOfItsFile() {
		TGSong song = song(null);

		String id = TGProgressIds.decide(song, LICKS);

		assertEquals(TGProgressIds.find(song(null), LICKS).get(), id);
		assertEquals(id, song.getProgressId());
		assertEquals(Optional.of(id), TGProgressIds.find(song, URI.create("file:///D:/elsewhere/licks.tg")));
	}

	@Test
	public void decidingGivesASongWithoutAFileANewId() {
		TGSong song = song(null);
		TGSong other = song(null);

		String id = TGProgressIds.decide(song, null);

		assertTrue(TGProgressIds.isId(id), id);
		assertEquals(id, song.getProgressId());
		assertEquals(id, TGProgressIds.decide(song, null));
		assertNotEquals(id, TGProgressIds.decide(other, null));
	}

	// on Windows "C:/Songs" and "c:/songs" are one folder: a file's id does not hang on the case of its path there
	@Test
	public void aFilesPlaceIsReadWithoutItsCaseWhereCaseTellsNothing() {
		URI written = URI.create("file:///C:/Songs/Licks.gp5");
		URI lower = URI.create("file:///c:/songs/licks.gp5");

		assertEquals(TGProgressIds.find(song(null), lower, true), TGProgressIds.find(song(null), written, true));
		assertEquals(TGProgressIds.find(song(null), lower, false), TGProgressIds.find(song(null), lower, true));
		assertNotEquals(TGProgressIds.find(song(null), lower, false), TGProgressIds.find(song(null), written, false));
		assertEquals(TGProgressIds.find(song(null), URI.create("FILE:///C:/Songs/Licks.gp5"), true), TGProgressIds.find(song(null), written, true));
	}

	// a place that is no file keeps its case: a web address's path tells two places apart
	@Test
	public void aPlaceThatIsNoFileIsReadWithItsCase() {
		URI written = URI.create("http://songs.example/Licks.gp5");
		URI lower = URI.create("http://songs.example/licks.gp5");

		assertNotEquals(TGProgressIds.find(song(null), lower, true), TGProgressIds.find(song(null), written, true));
		assertEquals(TGProgressIds.find(song(null), written, false), TGProgressIds.find(song(null), written, true));
	}

	// this computer folds the case exactly when it is Windows (its paths are apart by backslashes)
	@Test
	public void theCaseOfAPathTellsNothingOnWindowsOnly() {
		boolean windows = (File.separatorChar == 92);
		URI written = URI.create("file:///C:/Songs/Licks.gp5");

		assertEquals(TGProgressIds.find(song(null), written, windows), TGProgressIds.find(song(null), written));
		assertEquals(windows, TGProgressIds.find(song(null), written).equals(TGProgressIds.find(song(null), URI.create("file:///c:/songs/licks.gp5"))));
	}

	// the id a song carries is its id, whatever the case of its file's path
	@Test
	public void theIdASongCarriesIsNotFolded() {
		assertEquals(Optional.of("Carried-ID"), TGProgressIds.find(song("Carried-ID"), LICKS, true));
	}
}
