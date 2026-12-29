package app.tuxguitar.audio.ui;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.action.impl.transport.TGTransportStopAction;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGAudioStatus;
import app.tuxguitar.audio.TGRecordStart;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.util.TGContext;

/**
 * Tools > Record, the tool bar's Record button and the Recording window's: records from the caret, setting up a track
 * when none is armed, until Stop, the end of the song or of the last loop pass, or the audio device stopping
 * (TGRecordStart); run while it records, it stops.
 */
public class TGRecordToolPlugin extends TGAudioToolPlugin {

	public TGRecordToolPlugin() {
		super("audio.record");
	}

	// greyed while one is under way, or a practice session; without an audio device it says to choose one
	protected boolean isEnabled(TGContext context) {
		return TGAudioStatus.of(context).canRecord();
	}

	protected boolean isActive(TGContext context) {
		return TGAudioSession.getInstance(context).isRecording();
	}

	protected void doAction(TGContext context) {
		record(context);
	}

	// what Record does, from this item, the tool bar's button and the Recording window
	static void record(TGContext context) {
		if (TGAudioSession.getInstance(context).isRecording()) {
			new TGActionProcessor(context, TGTransportStopAction.NAME).process();
		} else {
			TGRecordStart.getInstance(context).press(TuxGuitar.getInstance().getTablatureEditor().getTablature().getCaret().getPosition());
		}
	}
}
