package app.tuxguitar.audio.action;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGTakeListening;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.util.TGContext;

/**
 * Stop, while listening to a take: what plays stops and listening ends (TGTakeListening.stop); with nothing listened to,
 * nothing happens. No undo step, the song not modified.
 */
public class TGStopListeningAction extends TGActionBase {

	public static final String NAME = "action.audio.take.stop-listening";

	public TGStopListeningAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGTakeListening.getInstance(getContext()).stop();
		context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
	}
}
