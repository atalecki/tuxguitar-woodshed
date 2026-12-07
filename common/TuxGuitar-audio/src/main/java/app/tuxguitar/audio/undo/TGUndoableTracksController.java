package app.tuxguitar.audio.undo;

import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.editor.undo.impl.TGUndoableEditComposite;
import app.tuxguitar.editor.undo.impl.track.TGUndoableTrackGeneric;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Undoes an action that changes some tracks as one step, by restoring each of them as it was: the tracks the action
 * changes, known before it runs; an action that did not succeed, or made nothing (madeNothing), is no undo step.
 */
abstract class TGUndoableTracksController implements TGUndoableActionController {

	public TGUndoableEdit startUndoable(TGContext context, TGActionContext actionContext) {
		TGUndoableEditComposite edit = new TGUndoableEditComposite();
		for (TGTrack track : this.tracks(context, actionContext)) {
			edit.addEdit(TGUndoableTrackGeneric.startUndo(context, track));
		}
		return edit;
	}

	public TGUndoableEdit endUndoable(TGContext context, TGActionContext actionContext, TGUndoableEdit undoableEdit) {
		if (!Boolean.TRUE.equals(actionContext.getAttribute(TGActionBase.ATTRIBUTE_SUCCESS)) || this.madeNothing(actionContext)) {
			return null;
		}
		List<TGUndoableEdit> edits = ((TGUndoableEditComposite) undoableEdit).getEdits();
		List<TGTrack> tracks = this.tracks(context, actionContext);
		for (int i = 0; i < edits.size(); i++) {
			((TGUndoableTrackGeneric) edits.get(i)).endUndo(tracks.get(i));
		}
		return undoableEdit;
	}

	// the tracks the action changes, the same before and after it runs
	abstract List<TGTrack> tracks(TGContext context, TGActionContext actionContext);

	// whether the action, though it succeeded, changed nothing
	abstract boolean madeNothing(TGActionContext actionContext);
}
