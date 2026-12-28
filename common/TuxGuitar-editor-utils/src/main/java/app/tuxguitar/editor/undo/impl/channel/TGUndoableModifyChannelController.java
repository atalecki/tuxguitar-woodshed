package app.tuxguitar.editor.undo.impl.channel;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.util.TGContext;

public class TGUndoableModifyChannelController implements TGUndoableActionController {

	public TGUndoableEdit startUndoable(TGContext context, TGActionContext actionContext) {
		return this.startUndo(context, ((TGChannel) actionContext.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_CHANNEL)).getChannelId());
	}

	// the undo step of the change of the channel, started
	protected TGUndoableModifyChannel startUndo(TGContext context, int channelId) {
		return TGUndoableModifyChannel.startUndo(context, channelId);
	}

	public TGUndoableEdit endUndoable(TGContext context, TGActionContext actionContext, TGUndoableEdit undoableEdit) {
		return ((TGUndoableModifyChannel) undoableEdit).endUndo();
	}
}
