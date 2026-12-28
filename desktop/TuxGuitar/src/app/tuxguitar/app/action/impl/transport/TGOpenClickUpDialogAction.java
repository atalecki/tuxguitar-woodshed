package app.tuxguitar.app.action.impl.transport;

import app.tuxguitar.editor.action.transport.TGTransportModeChoice;
import app.tuxguitar.util.TGContext;

// opens Transport > Play Mode on Interleaved Click-Up (for a shortcut: the menu has no item of its own for it)
public class TGOpenClickUpDialogAction extends TGOpenTransportModeDialogAction {

	public static final String NAME = "action.gui.open-click-up-dialog";

	public TGOpenClickUpDialogAction(TGContext context) {
		super(context, NAME, TGTransportModeChoice.INTERLEAVED_CLICK_UP);
	}
}
