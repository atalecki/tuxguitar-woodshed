package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;

/**
 * What an app would run on threads of their own, held until the test runs it.
 */
final class LaterRuns {

	private final List<Runnable> held = new ArrayList<Runnable>();

	void add(Runnable run) {
		this.held.add(run);
	}

	// those held so far; what they start is held in turn
	void run() {
		List<Runnable> started = new ArrayList<Runnable>(this.held);
		this.held.clear();
		started.forEach(Runnable::run);
	}
}
