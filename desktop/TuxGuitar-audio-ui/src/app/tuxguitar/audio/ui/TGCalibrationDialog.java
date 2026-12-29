package app.tuxguitar.audio.ui;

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
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * Calibrating the audio devices open (TGCalibration), as a dialog: how to connect them, Measure (Enter; then Measure
 * again), how many clicks were heard so far, what was found in plain words, Use (Enter) once an offset was found, and
 * Cancel. The
 * calibration has the audio device to itself while the dialog is open.
 */
final class TGCalibrationDialog {

	private static final float TEXT_WIDTH = 440f;
	private static final float TEXT_GAP = 14f;

	private final TGContext context;
	private final TGCalibration calibration;
	private final UIFactory factory;
	private final UIWindow dialog;
	private final UILabel told;
	private final UIButton measure;
	private final UIButton use;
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
		TGDialogParts.wrapped(this.factory, this.dialog, 1, 3, TEXT_WIDTH).setText(TuxGuitar.getProperty("audio.calibration.instructions"));
		this.told = TGDialogParts.wrapped(this.factory, this.dialog, 2, 3, TEXT_WIDTH);
		((UITableLayout) this.dialog.getLayout()).set(this.told, UITableLayout.MARGIN_TOP, TEXT_GAP);
		this.measure = TGDialogParts.button(this.factory, this.dialog, 3, 1, "audio.calibration.measure", this::measure);
		this.measure.setDefaultButton();
		this.use = TGDialogParts.button(this.factory, this.dialog, 3, 2, "audio.calibration.use", this::use);
		this.use.setEnabled(false);
		TGDialogParts.button(this.factory, this.dialog, 3, 3, "cancel", this.dialog::dispose);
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
		if (this.calibration.measure(heard -> this.showLater(() -> this.count(heard)), finding -> this.showLater(() -> this.found(finding)))) {
			this.measure.setEnabled(false);
			this.use.setEnabled(false);
			this.tell(TuxGuitar.getProperty("audio.calibration.playing"));
		}
	}

	private void count(int heard) {
		this.tell(TuxGuitar.getProperty("audio.calibration.count", new String[] {String.valueOf(heard), String.valueOf(TGCalibration.CLICKS)}));
	}

	private void found(TGCalibrationFinding finding) {
		this.tell(describe(finding));
		this.measure.setText(TuxGuitar.getProperty("audio.calibration.measure-again"));
		this.measure.setEnabled(true);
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
