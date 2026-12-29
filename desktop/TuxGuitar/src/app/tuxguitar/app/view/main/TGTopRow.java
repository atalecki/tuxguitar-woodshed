package app.tuxguitar.app.view.main;

import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * A row across the main window, under its main tool bar (whatever that shows, and when it is hidden), where a plugin
 * shows a panel of its own (the REC light): hidden, taking no room, until the plugin shows it. Glue only; on the UI
 * thread.
 */
public final class TGTopRow {

	private final TGContext context;
	private UIPanel panel;

	private TGTopRow(TGContext context) {
		this.context = context;
	}

	public static TGTopRow getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTopRow.class.getName(), TGTopRow::new);
	}

	UIPanel create(UIFactory factory, UIWindow window) {
		this.panel = factory.createPanel(window, false);
		this.panel.setVisible(false);
		return this.panel;
	}

	// null before the main window is made
	public UIPanel getPanel() {
		return this.panel;
	}

	// the window is laid out again, as the row appears, goes or holds something else
	public void show(boolean shown) {
		this.panel.setVisible(shown);
		TGWindow.getInstance(this.context).getWindow().layout();
	}
}
