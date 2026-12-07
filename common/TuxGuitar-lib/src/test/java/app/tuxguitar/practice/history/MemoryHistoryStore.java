package app.tuxguitar.practice.history;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A store of practice histories in memory, for tests: each id's history, what was added joined to what was there. It
 * tells which threads added to it, and fails as a folder does when told to (the next read or add throws).
 */
public final class MemoryHistoryStore implements TGPracticeHistoryStore {

	public final Map<String, TGPracticeHistory> kept = new ConcurrentHashMap<String, TGPracticeHistory>();
	// the name of the thread of each add, in order
	public final List<String> threads = Collections.synchronizedList(new ArrayList<String>());
	// how many of the next reads and adds fail
	public volatile int failing;

	private void fail() throws IOException {
		if (this.failing > 0) {
			this.failing--;
			throw new IOException("the folder is gone");
		}
	}

	public TGPracticeHistory read(String id) throws IOException {
		this.fail();
		return this.kept.getOrDefault(id, TGPracticeHistory.EMPTY);
	}

	public void add(String id, TGPracticeHistory entries) throws IOException {
		this.threads.add(Thread.currentThread().getName());
		this.fail();
		this.kept.merge(id, entries, TGPracticeHistory::with);
	}
}
