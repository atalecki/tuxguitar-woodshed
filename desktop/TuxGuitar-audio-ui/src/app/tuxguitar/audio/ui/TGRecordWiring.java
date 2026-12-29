package app.tuxguitar.audio.ui;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGRecordInput;
import app.tuxguitar.audio.TGRecordStart;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * Record on the desktop, set up at startup: which input to record from is asked in a dialog (TGRecordInputDialog) and
 * remembered in the audio module's settings, and the tool bar and menus update as a recording starts and ends. Glue
 * only: every decision is in common/TuxGuitar-audio.
 */
final class TGRecordWiring {

	private TGRecordWiring() {
	}

	static void install(TGContext context) {
		TGRecordStart start = TGRecordStart.getInstance(context);
		start.setQuestion(new TGRecordInputDialog(context));
		start.setRemembered(TGRecordInput.read(TGAudioPlugin.config(context)));
		start.setKeeper(input -> TGAudioPlugin.keep(context, input::write));
		TGAudioSession.getInstance(context).addRecordingWatcher(() -> TGSynchronizer.getInstance(context).executeLater(() -> TuxGuitar.getInstance().updateCache(true)));
	}
}
