package app.tuxguitar.editor.action.transport;

import java.util.function.Consumer;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Whether practice sessions (interleaved practice, interleaved click-up) are recorded and scored: "Record and score this
 * session" in Play Mode. Off until I turn it on, then as last chosen, whatever tracks are armed. The audio feature
 * offers it when it installs (its session start), and the app keeps it in its settings; without the audio feature it is
 * not offered. One per context.
 */
public final class TGSessionRecordingChoice {

	// set once as the app starts, read by the UI and the thread that starts a session
	private volatile boolean offered;
	private volatile boolean on;
	private volatile Consumer<Boolean> keeper = chosen -> {
	};

	private TGSessionRecordingChoice() {
	}

	public static TGSessionRecordingChoice getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGSessionRecordingChoice.class.getName(), unused -> new TGSessionRecordingChoice());
	}

	// sessions can be recorded from now on
	public void offer() {
		this.offered = true;
	}

	public boolean isOffered() {
		return this.offered;
	}

	// as the app kept it, and what keeps it from now on
	public void remember(boolean kept, Consumer<Boolean> keeper) {
		this.on = kept;
		this.keeper = keeper;
	}

	// kept, unless it is what it was
	public void choose(boolean on) {
		if (on != this.on) {
			this.on = on;
			this.keeper.accept(on);
		}
	}

	public boolean isOn() {
		return this.on;
	}
}
