package app.tuxguitar.app.action.impl.transport;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.app.action.impl.view.TGOpenViewAction;
import app.tuxguitar.app.view.dialog.transport.TGTransportModeDialog;
import app.tuxguitar.app.view.dialog.transport.TGTransportModeDialogController;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.transport.TGTransportModeChoice;
import app.tuxguitar.util.TGContext;

// opens Transport > Play Mode, on the mode last started
public class TGOpenTransportModeDialogAction extends TGActionBase {

	public static final String NAME = "action.gui.open-transport-mode-dialog";

	private final TGTransportModeChoice choice;

	public TGOpenTransportModeDialogAction(TGContext context) {
		this(context, NAME, null);
	}

	// the action named opens Play Mode on the mode given (none: on the mode last started)
	protected TGOpenTransportModeDialogAction(TGContext context, String name, TGTransportModeChoice choice) {
		super(context, name);
		this.choice = choice;
	}

	protected void processAction(TGActionContext tgActionContext){
		tgActionContext.setAttribute(TGTransportModeDialog.ATTRIBUTE_CHOICE, this.choice);
		tgActionContext.setAttribute(TGOpenViewAction.ATTRIBUTE_CONTROLLER, new TGTransportModeDialogController());
		TGActionManager.getInstance(getContext()).execute(TGOpenViewAction.NAME, tgActionContext);
	}
}
