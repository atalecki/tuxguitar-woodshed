package app.tuxguitar.audio.ui;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.audio.TGAudioStatus;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGScoreRecordingAction;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;

/**
 * Tools > Record: records the armed tracks from the caret, on a thread of its own (the action waits until the
 * recording ends: Stop, the end of the song or of the last loop pass, or the audio device stopping); then, its undo
 * step kept, scores the takes it made (TGScoreRecordingAction, on the UI thread: it does nothing with scoring my takes
 * off).
 */
public class TGRecordToolPlugin extends TGAudioToolPlugin {

	public TGRecordToolPlugin() {
		super("audio.record");
	}

	// greyed unless a recording can start (a device, an armed track, none under way)
	protected boolean isEnabled(TGContext context) {
		return TGAudioStatus.of(context).canRecord();
	}

	protected void doAction(TGContext context) {
		record(context);
	}

	// what Record does, from this item and the Recording window
	static void record(TGContext context) {
		TGActionProcessor processor = new TGActionProcessor(context, TGRecordAction.NAME);
		processor.setAttribute(TGRecordAction.ATTRIBUTE_START, TuxGuitar.getInstance().getTablatureEditor().getTablature().getCaret().getPosition());
		TGActionContext recording = processor.createActionContext();
		processor.setOnFinish(() -> score(context, recording));
		TGThreadManager.getInstance(context).start(() -> processor.processOnCurrentThread(recording));
	}

	// the takes the recording made, scored (the action runs on the UI thread)
	private static void score(TGContext context, TGActionContext recording) {
		TGActionProcessor scoring = new TGActionProcessor(context, TGScoreRecordingAction.NAME);
		scoring.setAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES, recording.getAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES));
		scoring.processOnCurrentThread();
	}
}
