package app.tuxguitar.app.action.impl.transport;

import app.tuxguitar.editor.action.transport.TGTransportModeChoice;
import app.tuxguitar.util.TGContext;

// opens Transport > Play Mode on Interleaved Practice (for a shortcut: the menu has no item of its own for it)
public class TGOpenPracticeDialogAction extends TGOpenTransportModeDialogAction {

	public static final String NAME = "action.gui.open-practice-dialog";

	public TGOpenPracticeDialogAction(TGContext context) {
		super(context, NAME, TGTransportModeChoice.INTERLEAVED_PRACTICE);
	}
}
