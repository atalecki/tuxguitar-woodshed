package app.tuxguitar.practice.history;

import static app.tuxguitar.practice.history.HistoryEntries.scored;
import static app.tuxguitar.practice.history.HistoryEntries.scores;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGSong;

/**
 * A song's practice history in a store: read under the id the song is known by (the one it carries, else its file's
 * place), the empty history for a song known by neither; the first entries added give the song its id, which it
 * carries from then on, wherever its file goes. Reading, and adding nothing, leave the song without one.
 */
public class TestSongHistory {

	private static final URI LICKS = URI.create("file:///C:/songs/licks.gp5");
	private static final URI ELSEWHERE = URI.create("file:///D:/elsewhere/licks.tg");

	// a store in memory: each id's history, what was added joined to what was there
	private final Map<String, TGPracticeHistory> kept = new HashMap<String, TGPracticeHistory>();
	private final TGSongHistory histories = new TGSongHistory(new TGPracticeHistoryStore() {
		public TGPracticeHistory read(String id) {
			return kept.getOrDefault(id, TGPracticeHistory.EMPTY);
		}

		public void add(String id, TGPracticeHistory entries) {
			kept.merge(id, entries, TGPracticeHistory::with);
		}
	});
	private final TGSong song = new TGFactory().newSong();

	private String scoresOf(TGSong song, URI location) throws IOException {
		return String.valueOf(this.histories.read(song, location).getScored().size());
	}

	@Test
	public void aSongKnownByNothingHasTheEmptyHistory() throws IOException {
		assertEquals("0", scoresOf(song, null));
		assertNull(song.getProgressId());
	}

	@Test
	public void readingLeavesTheSongWithoutAnId() throws IOException {
		this.histories.read(song, LICKS);

		assertNull(song.getProgressId());
		assertEquals("{}", kept.toString());
	}

	// a history has no entry yet: no id, and so nothing to save with the song
	@Test
	public void addingNothingLeavesTheSongWithoutAnId() throws IOException {
		this.histories.add(song, LICKS, TGPracticeHistory.EMPTY);

		assertNull(song.getProgressId());
		assertEquals("{}", kept.toString());
	}

	@Test
	public void theFirstEntriesGiveASongWithoutAFileItsId() throws IOException {
		this.histories.add(song, null, scores(scored(2, 1000L, 58)));
		this.histories.add(song, null, scores(scored(2, 2000L, 60)));

		assertEquals("[" + song.getProgressId() + "] 2", kept.keySet() + " " + scoresOf(song, null));
	}

	// a file that holds no id: its history is found by its place again, and follows the song once it carries the id
	@Test
	public void aSongIsFoundByItsFilesPlaceThenByTheIdItCarries() throws IOException {
		this.histories.add(song, LICKS, scores(scored(2, 1000L, 58)));
		TGSong openedAgain = new TGFactory().newSong();

		assertEquals("1 0 1", scoresOf(openedAgain, LICKS) + " " + scoresOf(openedAgain, ELSEWHERE) + " " + scoresOf(song, ELSEWHERE));
	}
}
