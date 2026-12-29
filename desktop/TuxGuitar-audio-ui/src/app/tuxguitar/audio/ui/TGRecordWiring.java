package app.tuxguitar.audio.ui;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.action.impl.file.TGSaveAsFileAction;
import app.tuxguitar.app.action.impl.transport.TGTransportPlayPauseAction;
import app.tuxguitar.app.action.impl.transport.TGTransportPlayStopAction;
import app.tuxguitar.audio.TGAudioConfig;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGCalibration;
import app.tuxguitar.audio.TGRecordInput;
import app.tuxguitar.audio.TGRecordStart;
import app.tuxguitar.audio.TGTakesWarning;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * Record on the desktop, set up at startup: which input to record from is asked in a dialog (TGRecordInputDialog) and
 * remembered in the audio module's settings, as is whether practice sessions are recorded, the Takes window opens on the take a recording made, a song with takes
 * saved in a format that cannot hold them is asked about (TGTakesWarningDialog), and the tool bar and menus update as a
 * recording starts and ends. Glue only: every decision is in common/TuxGuitar-audio.
 */
final class TGRecordWiring {

	// whether practice sessions are recorded and scored
	private static final String SESSION = "audio.record.session";

	private TGRecordWiring() {
	}

	static void install(TGContext context) {
		TGRecordStart start = TGRecordStart.getInstance(context);
		start.setQuestion(new TGRecordInputDialog(context));
		start.setRemembered(TGRecordInput.read(TGAudioConfig.read(context)));
		start.setKeeper(input -> TGAudioConfig.keep(context, input::write));
		TGSessionRecordingChoice.getInstance(context).remember(TGAudioConfig.read(context).getBooleanValue(SESSION, false), on -> TGAudioConfig.keep(context, config -> config.setValue(SESSION, on)));
		start.setTakeShown((track, take) -> TGSynchronizer.getInstance(context).executeLater(() -> TGTakesWindow.getInstance(context).show(track, take)));
		TGCalibration.getInstance(context).setOpener(TGSynchronizer.getInstance(context)::executeLater);
		TGCalibration.getInstance(context).refuse(TGTransportPlayPauseAction.NAME, TGTransportPlayStopAction.NAME);
		TGTakesWarning.install(context, TGSaveAsFileAction.NAME).setQuestion(new TGTakesWarningDialog(context));
		TGAudioSession.getInstance(context).addRecordingWatcher(() -> TGSynchronizer.getInstance(context).executeLater(() -> TuxGuitar.getInstance().updateCache(true)));
	}
}
