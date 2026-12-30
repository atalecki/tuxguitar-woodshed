package app.tuxguitar.audio.ui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.util.TGMessageDialogUtil;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGAudioConfig;
import app.tuxguitar.audio.TGAudioSettings;
import app.tuxguitar.audio.TGCalibration;
import app.tuxguitar.audio.TGCalibrationRefusal;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;

/**
 * The audio device settings: the devices connected are looked for as it opens, unless the device is busy; what the device does now (or why there is none), the host API, the input and output
 * devices of that host API (or the default ones), the input channels and the recording offset of the devices selected,
 * with Calibrate, which opens those devices to measure it. A kept host API or device that is not connected is listed too,
 * saying so, and stays selected. OK keeps them and opens those devices; when they do not open,
 * a message says why. Closed otherwise, the devices kept are open again; an offset calibrated and used stays.
 */
public class TGAudioSettingsDialog {

	private final TGContext context;
	private final TGLiveAudio audio;
	private final UIFactory factory;
	private UIWindow dialog;
	private UITableLayout layout;
	private UILabel status;
	private UIDropDownSelect<String> hostApi;
	private UIDropDownSelect<String> input;
	private UIDropDownSelect<String> output;
	private UISpinner inputChannels;
	private UISpinner recordingOffset;

	public TGAudioSettingsDialog(TGContext context) {
		this.context = context;
		this.audio = TGLiveAudio.getInstance(context);
		this.factory = TGApplication.getInstance(context).getFactory();
	}

	public void open() {
		this.audio.lookAgain();
		TGAudioSettings settings = TGAudioSettings.read(TGAudioConfig.read(this.context));
		this.layout = new UITableLayout();
		this.dialog = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), true, false);
		this.dialog.setLayout(this.layout);
		this.dialog.setText(TuxGuitar.getProperty("audio.settings.title"));
		this.status = this.factory.createLabel(this.dialog);
		this.status.setText(this.audio.describe());
		this.layout.set(this.status, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 3);
		this.hostApi = this.select(2, "audio.settings.host-api", this.audio.getHostApis(), settings.getHostApi());
		this.input = this.select(3, "audio.settings.input", this.audio.getInputs(settings.getHostApi()), settings.getInput());
		this.output = this.select(4, "audio.settings.output", this.audio.getOutputs(settings.getHostApi()), settings.getOutput());
		this.hostApi.addSelectionListener(event -> this.listDevices());
		this.inputChannels = this.spinner(5, 2, "audio.settings.input-channels", 0, 64, settings.getInputChannels());
		this.recordingOffset = this.spinner(6, 1, "audio.settings.recording-offset", -96000, 96000, this.audio.getRecordingOffset(this.selected()));
		this.input.addSelectionListener(event -> this.pick(this.input));
		this.output.addSelectionListener(event -> this.pick(this.output));
		TGDialogParts.button(this.factory, this.dialog, 6, 3, "audio.calibrate", this::calibrate);
		TGDialogParts.button(this.factory, this.dialog, 7, 1, "ok", this::choose);
		TGDialogParts.button(this.factory, this.dialog, 7, 3, "cancel", this.dialog::dispose);
		// after OK the devices kept are open already, and stay as they are
		this.dialog.addDisposeListener(event -> this.audio.reopenKept());
		TGDialogUtil.openDialog(this.dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// the default ("") first, then the names
	private UIDropDownSelect<String> select(int row, String key, List<String> names, String selected) {
		TGDialogParts.label(this.factory, this.dialog, row, key);
		UIDropDownSelect<String> select = this.factory.createDropDownSelect(this.dialog);
		this.layout.set(select, row, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 2, 320f, null, null);
		fill(select, names, selected);
		return select;
	}

	private static void fill(UIDropDownSelect<String> select, List<String> names, String selected) {
		select.removeItems();
		select.addItem(new UISelectItem<String>(TuxGuitar.getProperty("audio.settings.default"), ""));
		for (String name : names) {
			select.addItem(new UISelectItem<String>(name, name));
		}
		choose(select, selected);
	}

	// one that is not listed is listed last, as not connected: left selected, it is kept
	private static void choose(UIDropDownSelect<String> select, String selected) {
		select.setSelectedValue(selected);
		if (select.getSelectedValue() == null) {
			select.addItem(new UISelectItem<String>(TuxGuitar.getProperty("audio.settings.not-connected", new String[] {selected}), selected));
			select.setSelectedValue(selected);
		}
	}

	// the devices of the host API chosen
	private void listDevices() {
		fill(this.input, this.audio.getInputs(this.hostApi.getSelectedValue()), "");
		fill(this.output, this.audio.getOutputs(this.hostApi.getSelectedValue()), "");
		this.showOffset();
	}

	// a device picked while the host API is left at its default is one of the default host API's, which is chosen with it
	private void pick(UIDropDownSelect<String> device) {
		if (name(this.hostApi).isEmpty() && !name(device).isEmpty()) {
			this.hostApi.setSelectedValue(this.audio.getDefaultHostApi());
		}
		this.showOffset();
	}

	private void showOffset() {
		this.recordingOffset.setValue(this.audio.getRecordingOffset(this.selected()));
	}

	private TGAudioSettings selected() {
		return new TGAudioSettings(name(this.hostApi), name(this.input), name(this.output), this.inputChannels.getValue());
	}

	// the default ("") without a selection (null), as when the device kept is unplugged
	private static String name(UIDropDownSelect<String> select) {
		return Objects.requireNonNullElse(select.getSelectedValue(), "");
	}

	private UISpinner spinner(int row, int columns, String key, int minimum, int maximum, int value) {
		TGDialogParts.label(this.factory, this.dialog, row, key);
		UISpinner spinner = this.factory.createSpinner(this.dialog);
		spinner.setMinimum(minimum);
		spinner.setMaximum(maximum);
		spinner.setValue(value);
		this.layout.set(spinner, row, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, columns);
		return spinner;
	}

	// kept before the window closes: what it holds cannot be read after
	private void choose() {
		this.keep();
		this.dialog.dispose();
		TGAudioPlugin.showProblem(this.context);
	}

	// the devices selected are opened first, not kept, unless those open are busy (playing, recording, practising)
	private void calibrate() {
		Optional<TGCalibrationRefusal> busy = TGCalibration.getInstance(this.context).getBusy();
		if (busy.isPresent()) {
			TGMessageDialogUtil.errorMessage(this.context, this.dialog, busy.get().say());
		} else {
			TGAudioPlugin.open(this.context, this.selected());
			this.status.setText(this.audio.describe());
			this.calibrateOpened();
		}
	}

	private void calibrateOpened() {
		if (this.audio.isOpen()) {
			TGCalibrationDialog.open(this.context, this.dialog, this::calibrated);
		} else {
			TGAudioPlugin.showProblem(this.context);
		}
	}

	// what the device does now, and the offset used, if one was: one typed in stays otherwise
	private void calibrated(OptionalInt used) {
		if (!this.dialog.isDisposed()) {
			this.status.setText(this.audio.describe());
			used.ifPresent(this.recordingOffset::setValue);
		}
	}

	// the settings are kept, and their devices open
	private void keep() {
		TGAudioSettings settings = this.selected();
		TGAudioConfig.keep(this.context, settings::write);
		this.audio.keepRecordingOffset(settings, this.recordingOffset.getValue());
		TGAudioPlugin.open(this.context, settings);
	}
}
