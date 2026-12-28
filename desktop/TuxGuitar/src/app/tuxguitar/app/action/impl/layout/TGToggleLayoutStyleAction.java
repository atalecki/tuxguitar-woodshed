package app.tuxguitar.app.action.impl.layout;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.app.view.component.tab.TablatureEditor;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.graphics.control.TGLayout;
import app.tuxguitar.util.TGContext;

/** Turns one style flag of the tablature's layout on or off. */
public abstract class TGToggleLayoutStyleAction extends TGActionBase {

	private final int style;

	protected TGToggleLayoutStyleAction(TGContext context, String name, int style) {
		super(context, name);
		this.style = style;
	}

	@Override
	protected void processAction(TGActionContext context) {
		TGLayout layout = TablatureEditor.getInstance(getContext()).getTablature().getViewLayout();
		layout.setStyle( ( layout.getStyle() ^ this.style ) );
	}

}
