package app.tuxguitar.audio.ui;

import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.audio.TGInputLevel;
import app.tuxguitar.audio.TGTapMeter;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.widget.UICanvas;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.util.TGContext;

/**
 * An input's level on a meter of one bar, twice as high as the Sound Chain panel's. Glue only; on the UI thread.
 */
final class TGInputMeter {

	private static final float HEIGHT = 2 * TGMeterCanvas.BAR + 1f;

	private final TGTapMeter reader;
	private final TGMeterCanvas canvas;

	// in the panel's cell; clicked: what a click on it does
	TGInputMeter(TGContext context, UIFactory factory, UIPanel panel, int row, int column, float width, TGInputLevel level, Runnable clicked) {
		this.reader = new TGTapMeter(level.getTap(), level::getClipsSinceReset);
		this.canvas = TGMeterCanvas.one(factory, TGApplication.getInstance(context).getApplication().getAppearance(), panel, row, column, width, HEIGHT, clicked);
	}

	UICanvas getControl() {
		return this.canvas.getControl();
	}

	// the level now, of the input so named
	void show(String name) {
		this.canvas.show(this.reader.read(System.currentTimeMillis()), name);
	}
}
