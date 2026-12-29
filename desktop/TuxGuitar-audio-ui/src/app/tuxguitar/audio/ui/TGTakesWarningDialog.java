package app.tuxguitar.audio.ui;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGTakesWarningQuestion;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * The question what to do with a song whose takes the format chosen cannot hold, as a dialog: Save as .tg (Enter), Save
 * without takes, Cancel (closing it too: nothing is saved).
 */
final class TGTakesWarningDialog implements TGTakesWarningQuestion {

	private static final float TEXT_WIDTH = 420f;

	private final TGContext context;

	TGTakesWarningDialog(TGContext context) {
		this.context = context;
	}

	public void ask(String text, Runnable asTuxGuitar, Runnable withoutTakes) {
		TGSynchronizer.getInstance(this.context).executeLater(() -> this.open(text, asTuxGuitar, withoutTakes));
	}

	private void open(String text, Runnable asTuxGuitar, Runnable withoutTakes) {
		UIFactory factory = TGApplication.getInstance(this.context).getFactory();
		UIWindow dialog = factory.createWindow(TGWindow.getInstance(this.context).getWindow(), true, false);
		UITableLayout layout = new UITableLayout();
		dialog.setLayout(layout);
		dialog.setText(TuxGuitar.getProperty("audio.takes.warning.title"));
		UILabel label = factory.createWrapLabel(dialog);
		label.setText(text);
		layout.set(label, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, true, 1, 3, TEXT_WIDTH, null, null);
		UIButton first = TGDialogParts.button(factory, dialog, 2, 1, "audio.takes.warning.as-tuxguitar", () -> answer(dialog, asTuxGuitar));
		first.setDefaultButton();
		TGDialogParts.button(factory, dialog, 2, 2, "audio.takes.warning.without-takes", () -> answer(dialog, withoutTakes));
		TGDialogParts.button(factory, dialog, 2, 3, "cancel", dialog::dispose);
		TGDialogUtil.openDialog(dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	private static void answer(UIWindow dialog, Runnable answer) {
		dialog.dispose();
		answer.run();
	}
}
