package app.tuxguitar.audio.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.util.TGMessageDialogUtil;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGAudioStatus;
import app.tuxguitar.audio.TGCalibration;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.scoring.TGScoringPreset;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * The Recording window (not modal): whether a recording is under way (or why there is no device), Record (greyed
 * while one is under way, or a practice session), Score my takes and its preset (Relaxed, Normal, Strict), the scoring progress, and a row
 * per armed track with its input meter; while the audio devices were never calibrated it says so, with Calibrate. It shows TGAudioStatus and the scoring progress (TGScoringQueue), read on the
 * UI thread every 50 ms while the window is open: what it shows is decided there. Ticking Score my takes turns scoring
 * on through the install check on scoring's own thread (the box greyed meanwhile): it may offer the download; a refusal
 * leaves it off and is shown in an error message.
 */
public class TGRecordingWindow {

	private static final long POLL_MILLISECONDS = 50;

	private final TGContext context;
	private final UIFactory factory;
	private final ScheduledExecutorService poll = TGAudioPlugin.scheduler("TuxGuitar audio status");
	private UIWindow window;
	private UILabel state;
	private UIButton record;
	private UICheckBox scoring;
	private UIDropDownSelect<TGScoringPreset> preset;
	private UILabel progress;
	private UIPanel meters;
	// that the audio devices were never calibrated, with Calibrate; none while there is nothing to say
	private Optional<UIPanel> calibrationNote = Optional.empty();
	// the tracks the rows show, in order
	private List<TGTrack> shown = new ArrayList<TGTrack>();
	private final List<TGMeterRow> rows = new ArrayList<TGMeterRow>();

	public TGRecordingWindow(TGContext context) {
		this.context = context;
		this.factory = TGApplication.getInstance(context).getFactory();
	}

	public void open() {
		UITableLayout layout = new UITableLayout();
		this.window = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, true);
		this.window.setLayout(layout);
		this.window.setText(TuxGuitar.getProperty("audio.status.title"));
		this.state = this.factory.createLabel(this.window);
		layout.set(this.state, 1, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 1, 200f, null, null);
		this.record = this.factory.createButton(this.window);
		this.record.setText(TuxGuitar.getProperty("audio.record"));
		this.record.addSelectionListener(event -> TGRecordToolPlugin.record(this.context));
		layout.set(this.record, 1, 2, UITableLayout.ALIGN_RIGHT, UITableLayout.ALIGN_FILL, false, false, 1, 1, 80f, 25f, null);
		this.createScoring(layout);
		this.meters = this.factory.createPanel(this.window, false);
		this.window.addDisposeListener(event -> this.poll.shutdownNow());
		this.update();
		TGDialogUtil.openDialog(this.window, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
		this.poll.scheduleAtFixedRate(() -> TGSynchronizer.getInstance(this.context).executeLater(this::update), POLL_MILLISECONDS, POLL_MILLISECONDS, TimeUnit.MILLISECONDS);
	}

	// Score my takes, its preset beside it, and the scoring progress under them
	private void createScoring(UITableLayout layout) {
		TGTakeScoring takeScoring = TGTakeScoring.getInstance(this.context);
		this.scoring = this.factory.createCheckBox(this.window);
		this.scoring.setText(TuxGuitar.getProperty("audio.scoring.score-my-takes"));
		this.scoring.setSelected(takeScoring.isOn());
		this.scoring.addSelectionListener(event -> this.ticked(this.scoring.isSelected()));
		layout.set(this.scoring, 2, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false);
		this.preset = this.factory.createDropDownSelect(this.window);
		Arrays.stream(TGScoringPreset.values()).forEach(value -> this.preset.addItem(new UISelectItem<TGScoringPreset>(TuxGuitar.getProperty("audio.scoring.preset." + value.name().toLowerCase(Locale.ROOT)), value)));
		this.preset.setSelectedValue(takeScoring.getPreset());
		this.preset.addSelectionListener(event -> takeScoring.setPreset(this.preset.getSelectedValue()));
		this.preset.setToolTipText(TuxGuitar.getProperty("audio.scoring.preset"));
		layout.set(this.preset, 2, 2, UITableLayout.ALIGN_RIGHT, UITableLayout.ALIGN_CENTER, false, false, 1, 1, 80f, null, null);
		this.progress = this.factory.createLabel(this.window);
		layout.set(this.progress, 3, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 2, 200f, null, null);
	}

	// ticked: turned on through the install check, on scoring's own thread, the box greyed until it answers; unticked: off
	private void ticked(boolean on) {
		if (on) {
			this.scoring.setEnabled(false);
			TGScoringQueue.getInstance(this.context).turnOn(this::turnedOn);
		} else {
			TGTakeScoring.getInstance(this.context).turnOff();
		}
	}

	// on the UI thread: the box as scoring is now; a refusal shown
	private void turnedOn(String refusal) {
		this.scoring.setEnabled(true);
		this.scoring.setSelected(TGTakeScoring.getInstance(this.context).isOn());
		Optional.ofNullable(refusal).ifPresent(reason -> TGMessageDialogUtil.errorMessage(this.context, this.window, reason));
	}

	// on the UI thread
	private void update() {
		if (!this.window.isDisposed()) {
			this.follow();
		}
	}

	// a calibration opens the device again: the window stays as it is meanwhile
	private void follow() {
		if (!TGCalibration.getInstance(this.context).isUnderWay()) {
			this.show(TGAudioStatus.of(this.context));
		}
	}

	private void show(TGAudioStatus status) {
		this.state.setText(TuxGuitar.getProperty(status.getState()));
		this.record.setEnabled(status.canRecord());
		this.progress.setText(TGScoringQueue.getInstance(this.context).getProgress());
		this.followScoring();
		this.offerCalibration(status.needsCalibration());
		List<TGTrack> tracks = status.getMeters().stream().map(TGAudioStatus.Meter::getTrack).collect(Collectors.toList());
		if (!tracks.equals(this.shown)) {
			this.rebuild(tracks);
		}
		IntStream.range(0, this.rows.size()).forEach(row -> this.rows.get(row).show(status.getMeters().get(row)));
	}

	private void offerCalibration(boolean needed) {
		if (needed != this.calibrationNote.isPresent()) {
			this.calibrationNote.ifPresent(UIPanel::dispose);
			this.calibrationNote = Optional.of(needed).filter(Boolean::booleanValue).map(offered -> this.createCalibrationNote());
			this.fit();
		}
	}

	private UIPanel createCalibrationNote() {
		return TGDialogParts.calibrationNote(this.factory, this.window, 4, () -> TGCalibrationDialog.open(this.context, this.window, used -> this.update()));
	}

	private void fit() {
		this.window.pack();
		this.window.layout();
	}

	// the box as scoring is now (it may have been started or turned off elsewhere), unless it is being turned on
	private void followScoring() {
		if (this.scoring.isEnabled()) {
			this.scoring.setSelected(TGTakeScoring.getInstance(this.context).isOn());
		}
	}

	// a row per track armed now, on a panel of their own
	private void rebuild(List<TGTrack> tracks) {
		this.meters.dispose();
		this.meters = this.factory.createPanel(this.window, false);
		this.meters.setLayout(new UITableLayout());
		((UITableLayout) this.window.getLayout()).set(this.meters, 5, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2);
		this.rows.clear();
		IntStream.range(0, tracks.size()).forEach(row -> this.rows.add(new TGMeterRow(this.context, this.factory, this.meters, row + 1, tracks.get(row))));
		this.shown = tracks;
		this.fit();
	}
}
