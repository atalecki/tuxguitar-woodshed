package app.tuxguitar.app.action.impl.transport;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.app.view.dialog.progress.TGProgressWindow;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.util.TGContext;

// opens Transport > Progress..., the practice history of the song (it only reads: there whatever plays)
public class TGOpenProgressAction extends TGActionBase {

	public static final String NAME = "action.gui.open-progress";

	public TGOpenProgressAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext tgActionContext) {
		TGProgressWindow.getInstance(getContext()).show();
	}
}
