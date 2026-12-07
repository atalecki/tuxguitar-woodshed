package app.tuxguitar.practice.history;

import java.io.IOException;
import java.net.URI;
import java.util.Optional;

import app.tuxguitar.song.models.TGSong;

/**
 * The practice histories of songs in a store: a song's history is read and added to under its id (TGProgressIds), the
 * song known by the id it carries, else by the place of the file it was opened from (null: from none). Reading never
 * changes the song. The first entries added give the song its id, which it carries from then on (no edit: the song is
 * not marked modified), so that saving it writes the id; adding nothing gives it none.
 */
public final class TGSongHistory {

	private final TGPracticeHistoryStore store;

	public TGSongHistory(TGPracticeHistoryStore store) {
		this.store = store;
	}

	// the song's history; the empty one for a song that carries no id and has no file
	public TGPracticeHistory read(TGSong song, URI location) throws IOException {
		Optional<String> id = TGProgressIds.find(song, location);
		return (id.isPresent() ? this.store.read(id.get()) : TGPracticeHistory.EMPTY);
	}

	// adds the entries to the song's history
	public void add(TGSong song, URI location, TGPracticeHistory entries) throws IOException {
		if (!entries.isEmpty()) {
			this.store.add(TGProgressIds.decide(song, location), entries);
		}
	}
}
