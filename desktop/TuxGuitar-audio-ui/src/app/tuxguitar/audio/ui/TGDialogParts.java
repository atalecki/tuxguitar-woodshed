package app.tuxguitar.audio.ui;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UILayoutContainer;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.ui.widget.UIWindow;

/**
 * Parts of the audio dialogs, named by their message keys, at a cell of the dialog's table layout: a row's label
 * (column 1) and a button (OK, Cancel; in a panel too).
 */
final class TGDialogParts {

	private static final float NOTE_WIDTH = 240f;

	private TGDialogParts() {
	}

	static void label(UIFactory factory, UIWindow dialog, int row, String key) {
		UILabel label = factory.createLabel(dialog);
		label.setText(TuxGuitar.getProperty(key) + ":");
		((UITableLayout) dialog.getLayout()).set(label, row, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, false, false);
	}

	// in the row of the window: that the audio devices were never calibrated, and Calibrate
	static UIPanel calibrationNote(UIFactory factory, UIWindow window, int row, Runnable calibrate) {
		UIPanel note = factory.createPanel(window, false);
		note.setLayout(new UITableLayout(0f));
		wrapped(factory, note, 1, 1, NOTE_WIDTH).setText(TuxGuitar.getProperty("audio.calibration.note"));
		button(factory, note, 1, 2, "audio.calibrate", calibrate);
		((UITableLayout) window.getLayout()).set(note, row, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, false, 1, 2);
		return note;
	}

	// a text of its own row, over so many columns, wrapped at the width
	static UILabel wrapped(UIFactory factory, UILayoutContainer dialog, int row, int columns, float width) {
		UILabel text = factory.createWrapLabel(dialog);
		UITableLayout layout = (UITableLayout) dialog.getLayout();
		layout.set(text, row, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_TOP, true, false, 1, columns);
		layout.set(text, UITableLayout.PACKED_WIDTH, width);
		return text;
	}

	static UIButton button(UIFactory factory, UILayoutContainer dialog, int row, int column, String key, Runnable action) {
		UIButton button = factory.createButton(dialog);
		button.setText(TuxGuitar.getProperty(key));
		button.addSelectionListener(event -> action.run());
		((UITableLayout) dialog.getLayout()).set(button, row, column, UITableLayout.ALIGN_RIGHT, UITableLayout.ALIGN_FILL, true, false, 1, 1, 80f, 25f, null);
		return button;
	}
}
