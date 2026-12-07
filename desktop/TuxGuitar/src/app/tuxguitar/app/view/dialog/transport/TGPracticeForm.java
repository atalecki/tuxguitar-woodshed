package app.tuxguitar.app.view.dialog.transport;

import java.util.List;
import java.util.function.Function;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.practice.TGPracticeWording;
import app.tuxguitar.practice.TGTempoMode;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIControl;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;

/**
 * The form of a practice mode in Transport > Play Mode (Interleaved Practice, Interleaved Click-Up): numbered rows in
 * the mode's panel, each a field after its label, a checkbox or a line of text. Play Mode's Start runs the practice.
 */
final class TGPracticeForm {

	private final UIFactory factory;
	private final UIWindow window;
	private final UILegendPanel panel;
	private final UITableLayout layout;
	private UIDropDownSelect<TGPracticeUnitKind> units;

	// the rows go in the panel given, which lies in the window given
	TGPracticeForm(TGViewContext context, UIWindow window, UILegendPanel panel) {
		this.factory = TGApplication.getInstance(context.getContext()).getFactory();
		this.window = window;
		this.panel = panel;
		this.layout = new UITableLayout();
		this.panel.setLayout(this.layout);
	}

	// the unit kinds given (a measure, a line, a page, a beat, with markers in the song a marked section), the one given
	// chosen, or a measure when it is not among them (the last start's marked section, in a song without a marker)
	UIDropDownSelect<TGPracticeUnitKind> units(int row, String key, List<TGPracticeUnitKind> kinds, TGPracticeUnitKind chosen) {
		this.units = this.dropDown(row, key);
		for (TGPracticeUnitKind kind : kinds) {
			this.units.addItem(new UISelectItem<TGPracticeUnitKind>(TuxGuitar.getProperty("transport.practice.unit." + kind.getName()), kind));
		}
		this.units.setSelectedValue(kinds.contains(chosen) ? chosen : TGPracticeUnitKind.MEASURE);
		return this.units;
	}

	// the ways a tempo is given (percent of the written tempo, bpm), "Tempo given in", the one given chosen
	UIDropDownSelect<TGTempoMode> tempoModes(int row, TGTempoMode chosen) {
		UIDropDownSelect<TGTempoMode> modes = this.dropDown(row, "transport.click-up.tempo-mode");
		for (TGTempoMode mode : TGTempoMode.values()) {
			modes.addItem(new UISelectItem<TGTempoMode>(TuxGuitar.getProperty("transport.click-up.tempo-mode." + mode.getName()), mode));
		}
		modes.setSelectedValue(chosen);
		return modes;
	}

	// an empty drop-down list
	<T> UIDropDownSelect<T> dropDown(int row, String key) {
		UIDropDownSelect<T> dropDown = this.factory.createDropDownSelect(this.panel);
		this.label(row, TuxGuitar.getProperty(key), dropDown);
		return dropDown;
	}

	// a value from the least to the most: one outside comes to the nearer end
	UISpinner spinner(int row, String key, int value, int least, int most) {
		UISpinner spinner = this.createSpinner(value, least, most);
		this.label(row, TuxGuitar.getProperty(key), spinner);
		return spinner;
	}

	// as spinner, for the units per block (after units): its label names the units chosen ("Measures per block"), anew as
	// another unit is chosen
	UISpinner blockSpinner(int row, int value, int least, int most) {
		return this.namedSpinner(row, value, least, most, kind -> TGPracticeWording.blockField(kind, TuxGuitar::getProperty));
	}

	// as spinner, its label as the name gives it for the units chosen, anew as another unit is chosen
	private UISpinner namedSpinner(int row, int value, int least, int most, Function<TGPracticeUnitKind, String> name) {
		UISpinner spinner = this.createSpinner(value, least, most);
		UILabel label = this.label(row, "", spinner);
		this.rename(label, name);
		this.units.addSelectionListener(event -> this.rename(label, name));
		return spinner;
	}

	private UISpinner createSpinner(int value, int least, int most) {
		UISpinner spinner = this.factory.createSpinner(this.panel);
		limit(spinner, least, most);
		spinner.setValue(Math.max(least, Math.min(value, most)));
		return spinner;
	}

	// a label of another length lays the window out again
	private void rename(UILabel label, Function<TGPracticeUnitKind, String> name) {
		label.setText(name.apply(this.units.getSelectedValue()) + ":");
		this.window.layout();
	}

	// the spinner's values from the least to the most (the least not past the most), its value brought to the nearer end
	// when outside; set so that neither bound is ever past the other on the way
	static void limit(UISpinner spinner, int least, int most) {
		int value = spinner.getValue();
		spinner.setMinimum(0);
		spinner.setMaximum(most);
		spinner.setMinimum(least);
		spinner.setValue(Math.max(least, Math.min(value, most)));
	}

	// the control on the row, after its label, the text given
	private UILabel label(int row, String text, UIControl control) {
		UILabel label = this.factory.createLabel(this.panel);
		label.setText(text + ":");
		this.layout.set(label, row, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false);
		this.layout.set(control, row, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false);
		return label;
	}

	UICheckBox checkBox(int row, String key, boolean selected) {
		UICheckBox checkBox = this.factory.createCheckBox(this.panel);
		checkBox.setText(TuxGuitar.getProperty(key));
		checkBox.setSelected(selected);
		this.layout.set(checkBox, row, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		return checkBox;
	}

	// a line of text across the row, empty at first
	UILabel text(int row) {
		UILabel text = this.factory.createLabel(this.panel);
		this.layout.set(text, row, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		return text;
	}

	// the window laid out again, as a text of another length needs
	void layout() {
		this.window.layout();
	}
}
