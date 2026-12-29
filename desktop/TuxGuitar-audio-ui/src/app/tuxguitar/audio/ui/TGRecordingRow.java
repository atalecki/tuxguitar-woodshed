package app.tuxguitar.audio.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.system.icons.TGIconManager;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.main.TGTopRow;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGInputLevel;
import app.tuxguitar.audio.TGRecordingLight;
import app.tuxguitar.audio.TGRecordingNow;
import app.tuxguitar.audio.TGTapMeter;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIImageView;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.util.TGContext;

/**
 * The REC light under the main window's tool bar (TGTopRow) while something records: the red light, the time, each
 * armed track's name and input meter (a click on it resets the clip indicator), and the warning that an input is
 * silent. It shows what TGRecordingLight reads: glue only, on the UI thread.
 */
final class TGRecordingRow {

	private static final float TIME_WIDTH = 70f;
	// beside a meter
	private static final float GAP = 8f;
	private static final float METER_WIDTH = 160f;
	private static final float METER_HEIGHT = 2 * TGMeterCanvas.BAR + 1f;

	private final TGContext context;
	// what the row holds now: its panel, the tracks it was made for (none: hidden) and their meters
	private UIPanel content;
	private List<TGTrack> tracks = Collections.emptyList();
	private final List<Runnable> meters = new ArrayList<Runnable>();
	private UILabel time;
	private UILabel warning;

	TGRecordingRow(TGContext context) {
		this.context = context;
		TGRecordingLight.getInstance(context).setFollowed(() -> TuxGuitar.getInstance().getTablatureEditor().getTablature().getCaret().getTrack());
	}

	// while there is a main window
	void update() {
		Optional.ofNullable(TGTopRow.getInstance(this.context).getPanel()).filter(row -> !row.isDisposed()).ifPresent(this::update);
	}

	private void update(UIPanel row) {
		TGRecordingLight.getInstance(this.context).read().ifPresentOrElse(now -> this.show(row, now), this::hide);
	}

	private void hide() {
		if (this.content != null) {
			this.clear();
			TGTopRow.getInstance(this.context).show(false);
		}
	}

	private void clear() {
		if (this.content != null) {
			this.content.dispose();
			this.content = null;
			this.meters.clear();
		}
	}

	private void show(UIPanel row, TGRecordingNow now) {
		if (!this.isBuiltFor(now.getTracks())) {
			this.build(row, now.getTracks());
		}
		this.time.setText(TuxGuitar.getProperty("audio.recording.light", new String[] {now.getTime()}));
		this.warning.setText(now.getWarning());
		this.warning.setToolTipText(now.getWarning());
		this.meters.forEach(Runnable::run);
	}

	private boolean isBuiltFor(List<TGTrack> tracks) {
		return this.content != null && tracks.equals(this.tracks);
	}

	private void build(UIPanel row, List<TGTrack> tracks) {
		this.clear();
		UIFactory factory = TGApplication.getInstance(this.context).getFactory();
		UITableLayout around = new UITableLayout(0f);
		row.setLayout(around);
		this.content = factory.createPanel(row, false);
		around.set(this.content, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		UITableLayout layout = new UITableLayout();
		this.content.setLayout(layout);
		UIImageView light = factory.createImageView(this.content);
		light.setImage(TGIconManager.getInstance(this.context).getImageByName(TGIconManager.TRANSPORT_ICON_RECORDING));
		layout.set(light, 1, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false);
		this.time = factory.createLabel(this.content);
		layout.set(this.time, 1, 2, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false, 1, 1, TIME_WIDTH, null, null);
		IntStream.range(0, tracks.size()).forEach(index -> this.meter(factory, layout, tracks.get(index), 3 + 2 * index));
		this.warning = factory.createLabel(this.content);
		layout.set(this.warning, 1, 3 + 2 * tracks.size(), UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false);
		this.tracks = tracks;
		TGTopRow.getInstance(this.context).show(true);
	}

	// the track's name and its meter, from the column on
	private void meter(UIFactory factory, UITableLayout layout, TGTrack track, int column) {
		UILabel name = factory.createLabel(this.content);
		name.setText(track.getName());
		layout.set(name, 1, column, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false);
		TGInputLevel input = TGAudioSession.getInstance(this.context).getInputLevel(track);
		TGTapMeter reader = new TGTapMeter(input.getTap(), input::getClipsSinceReset);
		TGMeterCanvas meter = TGMeterCanvas.one(factory, TGApplication.getInstance(this.context).getApplication().getAppearance(), this.content, 1, column + 1, METER_WIDTH, METER_HEIGHT, () -> TGMeterRow.resetClip(this.context, track));
		layout.set(meter.getControl(), UITableLayout.FILL_X, false);
		layout.set(meter.getControl(), UITableLayout.MARGIN_LEFT, GAP);
		layout.set(meter.getControl(), UITableLayout.MARGIN_RIGHT, GAP);
		this.meters.add(() -> meter.show(reader.read(System.currentTimeMillis()), track.getName()));
	}
}
