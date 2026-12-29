package app.tuxguitar.audio.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGInputLevel;
import app.tuxguitar.audio.TGInputMeters;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.audio.TGRecordInputQuestion;
import app.tuxguitar.audio.TGTapMeter;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.ui.widget.UIRadioButton;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * The question which input to record from, as a dialog: each input channel of the device with its live meter (the
 * Recording window's), so I play and choose the one that moves; the first chosen at first. Devices never calibrated are
 * said to be, with Calibrate, after which it asks again. Record answers; Cancel, or closing it, declines.
 */
final class TGRecordInputDialog implements TGRecordInputQuestion {

	private static final long POLL_MILLISECONDS = 50;
	private static final float METER_WIDTH = 220f;
	private static final float METER_HEIGHT = 2 * TGMeterCanvas.BAR + 1f;

	private final TGContext context;

	TGRecordInputDialog(TGContext context) {
		this.context = context;
	}

	public void ask(String device, int channels, IntConsumer chosen) {
		new Asking(this.context, device).open(chosen);
	}

	/** One asking: the dialog, its meters fed until it closes. */
	private static final class Asking {

		private final TGContext context;
		private final String device;
		private final UIFactory factory;
		private final TGInputMeters meters;
		private final UIWindow dialog;
		private final List<UIRadioButton> inputs = new ArrayList<UIRadioButton>();
		private final List<Runnable> shown = new ArrayList<Runnable>();
		private final ScheduledExecutorService poll = TGAudioPlugin.scheduler("TuxGuitar input meters");

		Asking(TGContext context, String device) {
			this.context = context;
			this.device = device;
			this.factory = TGApplication.getInstance(context).getFactory();
			this.meters = TGInputMeters.listen(TGAudioSession.getInstance(context).getDevice());
			this.dialog = this.factory.createWindow(TGWindow.getInstance(context).getWindow(), true, false);
			this.dialog.setLayout(new UITableLayout());
			this.dialog.setText(TuxGuitar.getProperty("audio.record.input.title"));
			this.label(1, device);
			this.label(2, TuxGuitar.getProperty("audio.record.input.text"));
		}

		private void label(int row, String text) {
			UILabel label = this.factory.createLabel(this.dialog);
			label.setText(text);
			((UITableLayout) this.dialog.getLayout()).set(label, row, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		}

		void open(IntConsumer chosen) {
			UIPanel rows = this.factory.createPanel(this.dialog, false);
			rows.setLayout(new UITableLayout());
			((UITableLayout) this.dialog.getLayout()).set(rows, 3, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2);
			IntStream.rangeClosed(1, this.meters.getLevels().size()).forEach(channel -> this.input(rows, channel));
			this.inputs.get(0).setSelected(true);
			if (TGLiveAudio.getInstance(this.context).needsCalibration()) {
				TGDialogParts.calibrationNote(this.factory, this.dialog, 4, () -> this.calibrate(chosen));
			}
			TGDialogParts.button(this.factory, this.dialog, 5, 1, "audio.record", () -> this.choose(chosen));
			TGDialogParts.button(this.factory, this.dialog, 5, 2, "cancel", this.dialog::dispose);
			this.dialog.addDisposeListener(event -> this.closed());
			this.poll.scheduleAtFixedRate(() -> TGSynchronizer.getInstance(this.context).executeLater(this::show), POLL_MILLISECONDS, POLL_MILLISECONDS, TimeUnit.MILLISECONDS);
			TGDialogUtil.openDialog(this.dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
		}

		// an input channel's row: its button and its meter (a click on it chooses the channel too)
		private void input(UIPanel rows, int channel) {
			String name = TuxGuitar.getProperty("audio.record.input.channel", new String[] {String.valueOf(channel)});
			UIRadioButton button = this.factory.createRadioButton(rows);
			button.setText(name);
			((UITableLayout) rows.getLayout()).set(button, channel, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false);
			this.inputs.add(button);
			TGInputLevel level = this.meters.getLevels().get(channel - 1);
			TGTapMeter reader = new TGTapMeter(level.getTap(), level::getClipsSinceReset);
			TGMeterCanvas meter = TGMeterCanvas.one(this.factory, TGApplication.getInstance(this.context).getApplication().getAppearance(), rows, channel, 2, METER_WIDTH, METER_HEIGHT, () -> this.select(button));
			this.shown.add(() -> meter.show(reader.read(System.currentTimeMillis()), name));
		}

		private void select(UIRadioButton chosen) {
			this.inputs.forEach(button -> button.setSelected(button == chosen));
		}

		// on the UI thread
		private void show() {
			if (!this.dialog.isDisposed()) {
				this.shown.forEach(Runnable::run);
			}
		}

		private void choose(IntConsumer chosen) {
			int channel = 1 + IntStream.range(0, this.inputs.size()).filter(index -> this.inputs.get(index).isSelected()).findFirst().orElse(0);
			this.dialog.dispose();
			chosen.accept(channel);
		}

		// this dialog closes, as its meters listen to the device the calibration opens again; then it asks anew
		private void calibrate(IntConsumer chosen) {
			this.dialog.dispose();
			TGCalibrationDialog.open(this.context, TGWindow.getInstance(this.context).getWindow(), () -> this.askAgain(chosen));
		}

		// unless the devices no longer open: a message says why
		private void askAgain(IntConsumer chosen) {
			if (TGLiveAudio.getInstance(this.context).isOpen()) {
				new Asking(this.context, this.device).open(chosen);
			} else {
				TGAudioPlugin.showProblem(this.context);
			}
		}

		private void closed() {
			this.poll.shutdownNow();
			this.meters.close();
		}
	}
}
