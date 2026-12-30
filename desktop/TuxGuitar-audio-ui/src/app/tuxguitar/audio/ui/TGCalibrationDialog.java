package app.tuxguitar.audio.ui;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.util.TGMessageDialogUtil;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGCalibration;
import app.tuxguitar.audio.TGCalibrationFinding;
import app.tuxguitar.audio.TGCalibrationRefusal;
import app.tuxguitar.audio.TGCalibrationWay;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIRadioButton;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * Calibrating the audio devices open (TGCalibration), as a dialog: over a cable or microphone or by playing along,
 * what to do for the way chosen, Measure (Enter; then Measure again), how many clicks or hits were heard so far, what
 * was found in plain words, Use (Enter) once an offset was found, and Cancel. The calibration has the audio device to
 * itself while the dialog is open.
 */
final class TGCalibrationDialog {

	private static final float TEXT_WIDTH = 440f;
	private static final float TEXT_GAP = 14f;

	private final TGContext context;
	private final TGCalibration calibration;
	private final UIFactory factory;
	private final UIWindow dialog;
	private final Map<TGCalibrationWay, UIRadioButton> ways = new EnumMap<TGCalibrationWay, UIRadioButton>(TGCalibrationWay.class);
	private final UILabel instructions;
	private final UILabel told;
	private final UIButton measure;
	private final UIButton use;
	// chosen
	private TGCalibrationWay way;
	// the offset used, once Use was pressed
	private OptionalInt used = OptionalInt.empty();

	// closed: run on the UI thread once the dialog closed and the audio device is free again, or when it cannot start,
	// which a message says; told the recording offset used, none unless Use was pressed
	static void open(TGContext context, UIWindow parent, Consumer<OptionalInt> closed) {
		Optional<TGCalibrationRefusal> refusal = TGCalibration.getInstance(context).begin();
		if (refusal.isPresent()) {
			TGMessageDialogUtil.errorMessage(context, parent, refusal.get().say());
			closed.accept(OptionalInt.empty());
		} else {
			new TGCalibrationDialog(context, parent).open(closed);
		}
	}

	private TGCalibrationDialog(TGContext context, UIWindow parent) {
		this.context = context;
		this.calibration = TGCalibration.getInstance(context);
		this.factory = TGApplication.getInstance(context).getFactory();
		this.dialog = this.factory.createWindow(parent, true, false);
		this.dialog.setLayout(new UITableLayout());
		this.dialog.setText(TuxGuitar.getProperty("audio.calibration.title"));
		for (TGCalibrationWay way : TGCalibrationWay.values()) {
			this.ways.put(way, this.offer(way));
		}
		this.instructions = this.text(3);
		this.told = this.text(4);
		this.measure = TGDialogParts.button(this.factory, this.dialog, 5, 1, "audio.calibration.measure", this::measure);
		this.measure.setDefaultButton();
		this.use = TGDialogParts.button(this.factory, this.dialog, 5, 2, "audio.calibration.use", this::use);
		TGDialogParts.button(this.factory, this.dialog, 5, 3, "cancel", this.dialog::dispose);
		this.choose(this.calibration.getWay());
	}

	private UIRadioButton offer(TGCalibrationWay way) {
		UIRadioButton button = this.factory.createRadioButton(this.dialog);
		button.setText(say("way", way));
		button.addSelectionListener(event -> this.pick());
		((UITableLayout) this.dialog.getLayout()).set(button, way.ordinal() + 1, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 3);
		return button;
	}

	private UILabel text(int row) {
		UILabel text = TGDialogParts.wrapped(this.factory, this.dialog, row, 3, TEXT_WIDTH);
		((UITableLayout) this.dialog.getLayout()).set(text, UITableLayout.MARGIN_TOP, TEXT_GAP);
		return text;
	}

	// the message for that way of calibrating: {0} the clicks that count, {1} those before that give the tempo
	private static String say(String message, TGCalibrationWay way) {
		return TuxGuitar.getProperty(key(message, way), new String[] {String.valueOf(way.getClicks()), String.valueOf(way.getCountIn())});
	}

	private static String key(String message, TGCalibrationWay way) {
		return "audio.calibration." + message + "." + way.getKey();
	}

	// a button left for another tells its listeners too, and so does the one chosen already
	private void pick() {
		TGCalibrationWay picked = this.ways.keySet().stream().filter(way -> this.ways.get(way).isSelected()).findFirst().orElse(this.way);
		if (picked != this.way) {
			this.choose(picked);
			this.dialog.pack();
		}
	}

	// it starts anew: what the other way found, or why it did not, is no longer shown nor to be used
	private void choose(TGCalibrationWay chosen) {
		this.way = chosen;
		this.ways.forEach((way, button) -> button.setSelected(way == chosen));
		this.instructions.setText(say("instructions", chosen));
		this.told.setText("");
		this.measure.setText(TuxGuitar.getProperty("audio.calibration.measure"));
		this.measure.setDefaultButton();
		this.use.setEnabled(false);
	}

	private void open(Consumer<OptionalInt> closed) {
		this.dialog.addDisposeListener(event -> this.calibration.end(() -> this.later(() -> closed.accept(this.used))));
		TGDialogUtil.openDialog(this.dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	private void later(Runnable shown) {
		TGSynchronizer.getInstance(this.context).executeLater(shown::run);
	}

	// what the measuring thread tells is shown unless the dialog closed meanwhile
	private void showLater(Runnable shown) {
		this.later(() -> {
			if (!this.dialog.isDisposed()) {
				shown.run();
			}
		});
	}

	private void measure() {
		if (this.calibration.measure(this.way, heard -> this.showLater(() -> this.count(heard)), finding -> this.showLater(() -> this.found(finding)))) {
			this.setChoosing(false);
			this.use.setEnabled(false);
			this.tell(say("playing", this.way));
		}
	}

	// nothing else to choose or start while it measures
	private void setChoosing(boolean choosing) {
		this.measure.setEnabled(choosing);
		this.ways.values().forEach(button -> button.setEnabled(choosing));
	}

	private void count(int heard) {
		this.tell(TuxGuitar.getProperty(key("count", this.way), new String[] {String.valueOf(heard), String.valueOf(this.way.getClicks())}));
	}

	private void found(TGCalibrationFinding finding) {
		this.tell(describe(finding));
		this.measure.setText(TuxGuitar.getProperty("audio.calibration.measure-again"));
		this.setChoosing(true);
		this.use.setEnabled(finding.isFound());
		answerWith(finding.isFound() ? this.use : this.measure);
		this.dialog.pack();
	}

	private static String describe(TGCalibrationFinding finding) {
		String said = String.join("\n", finding.say());
		return (finding.isFound() ? said + "\n\n" + TuxGuitar.getProperty("audio.calibration.from-now-on") : said);
	}

	// Enter presses it: Cancel, which had the focus while measuring, would lose what was found
	private static void answerWith(UIButton button) {
		button.setDefaultButton();
		button.setFocus();
	}

	private void tell(String text) {
		this.told.setText(text);
		this.dialog.layout();
	}

	private void use() {
		this.used = this.calibration.use();
		this.dialog.dispose();
	}
}
