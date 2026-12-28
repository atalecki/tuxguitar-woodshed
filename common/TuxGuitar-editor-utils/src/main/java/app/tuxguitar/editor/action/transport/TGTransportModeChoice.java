package app.tuxguitar.editor.action.transport;

import java.util.concurrent.atomic.AtomicReference;

import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The modes Transport > Play Mode offers: Simple and Training set the player's mode; Interleaved Practice and
 * Interleaved Click-Up start a session at once. Play Mode opens on the mode last started there: a session's, kept for
 * the app's run, else the player's own mode (which a song loaded since may have set).
 */
public enum TGTransportModeChoice {
	SIMPLE(false), TRAINING(false), INTERLEAVED_PRACTICE(true), INTERLEAVED_CLICK_UP(true);

	private final boolean session;

	TGTransportModeChoice(boolean session) {
		this.session = session;
	}

	// whether confirming it starts a session (its button reads Start), rather than setting the player's mode
	public boolean isSession() {
		return this.session;
	}

	// the mode confirmed in Play Mode
	public static void choose(TGContext context, TGTransportModeChoice choice) {
		last(context).set(choice);
	}

	// the mode Play Mode opens on
	public static TGTransportModeChoice opening(TGContext context) {
		TGTransportModeChoice last = last(context).get();
		return (last.session ? last : ofPlayer(MidiPlayer.getInstance(context).getMode()));
	}

	private static TGTransportModeChoice ofPlayer(MidiPlayerMode mode) {
		return (mode.getType() == MidiPlayerMode.TYPE_CUSTOM ? TRAINING : SIMPLE);
	}

	private static AtomicReference<TGTransportModeChoice> last(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTransportModeChoice.class.getName(), unused -> new AtomicReference<TGTransportModeChoice>(SIMPLE));
	}
}
