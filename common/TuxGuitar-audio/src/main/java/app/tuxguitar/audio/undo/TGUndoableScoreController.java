package app.tuxguitar.audio.undo;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.util.TGContext;

/**
 * Undoes scoring (TGScoreTakeAction, TGScoreRecordingAction) as one step, "Score take": the action keeps its results
 * through the edit this starts (TGUndoableTakeScores, left in its action context until it ends). Scoring that kept no
 * result (refused, declined, nothing to score) is no undo step.
 */
public class TGUndoableScoreController implements TGUndoableActionController {

	public TGUndoableEdit startUndoable(TGContext context, TGActionContext actionContext) {
		TGUndoableTakeScores edit = new TGUndoableTakeScores(context);
		actionContext.setAttribute(TGUndoableTakeScores.ATTRIBUTE_EDIT, edit);
		return edit;
	}

	public TGUndoableEdit endUndoable(TGContext context, TGActionContext actionContext, TGUndoableEdit undoableEdit) {
		actionContext.removeAttribute(TGUndoableTakeScores.ATTRIBUTE_EDIT);
		TGUndoableTakeScores edit = (TGUndoableTakeScores) undoableEdit;
		return (edit.isEmpty() ? null : edit);
	}
}
