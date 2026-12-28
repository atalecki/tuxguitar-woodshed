package app.tuxguitar.practice.history;

import java.io.IOException;

/**
 * Where the practice histories are kept, one per song id (TGProgressIds). A history only grows: entries are added,
 * never changed or taken out. Adding a scored measure that is there already changes nothing that is read (it counts
 * once), so adding the same scores again, after a redo or a crash, is safe.
 */
public interface TGPracticeHistoryStore {

	// the history of the song with that id; the empty one when nothing was ever added
	TGPracticeHistory read(String id) throws IOException;

	// adds the entries to the history of the song with that id
	void add(String id, TGPracticeHistory entries) throws IOException;
}
