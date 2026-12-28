package app.tuxguitar.app.view.main;

import java.util.Arrays;
import java.util.Optional;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.system.keybindings.KeyBindingActionManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.util.TGSyncProcessLocked;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.practice.TGPracticeWording;
import app.tuxguitar.practice.TGRestLayout;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIFont;
import app.tuxguitar.ui.resource.UIFontModel;
import app.tuxguitar.ui.resource.UIPainter;
import app.tuxguitar.ui.resource.UISize;
import app.tuxguitar.ui.widget.UICanvas;
import app.tuxguitar.ui.widget.UILayoutContainer;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;

/**
 * Over the main window's content, in a break of an interleaved practice session timed by the interval clock (see
 * MidiPlayer.getRest): "Rest", the break's time left large ("0:12"), what comes next ("Next: Line 7") and, while a
 * session that records has scored a pass, its score ("Last: 82"), so that the score is out of sight while the player
 * rests; the lines as TGPracticeWording.rest words them, laid as TGRestLayout says. It is there only while the break counts down: Pause or Stop lifts it.
 * Clicks on it do nothing; the app's key bindings still work on it. Shown again on each redraw, update and player event,
 * until the window goes.
 */
public class TGRestOverlay implements TGEventListener {

	private final TGContext context;
	private final UIFactory factory;
	private final UIWindow window;
	private final UICanvas canvas;
	private final UIColor background;
	private final UIColor[] colors;
	private final UIFont[] fonts = new UIFont[TGRestLayout.lines()];
	private final TGSyncProcessLocked show;
	// the lines shown, "Rest", the time left, what comes next and the last score; none while hidden
	private String[] lines;
	// the unit the fonts were made for
	private float unit;

	private TGRestOverlay(TGContext context, UIFactory factory, UIWindow window) {
		this.context = context;
		this.factory = factory;
		this.window = window;
		this.canvas = factory.createCanvas(window, false);
		this.background = factory.createColor(24, 24, 28);
		this.colors = new UIColor[] {factory.createColor(200, 200, 205), factory.createColor(245, 245, 245), factory.createColor(200, 200, 205), factory.createColor(200, 200, 205)};
		this.show = new TGSyncProcessLocked(context, this::show);
	}

	// the overlay of the main window, hidden until a break counts down; the window lays it over its content
	public static UICanvas create(TGContext context, UIFactory factory, UIWindow window) {
		TGRestOverlay overlay = new TGRestOverlay(context, factory, window);
		overlay.canvas.setVisible(false);
		overlay.canvas.raise();
		overlay.canvas.addPaintListener(event -> overlay.paint(event.getPainter()));
		KeyBindingActionManager.getInstance(context).appendListenersTo(overlay.canvas);
		overlay.listen();
		return overlay.canvas;
	}

	private void listen() {
		TGEditorManager editor = TGEditorManager.getInstance(this.context);
		MidiPlayer player = MidiPlayer.getInstance(this.context);
		editor.addRedrawListener(this);
		editor.addUpdateListener(this);
		player.addListener(this);
		this.canvas.addDisposeListener(event -> {
			editor.removeRedrawListener(this);
			editor.removeUpdateListener(this);
			player.removeListener(this);
			this.dispose();
		});
	}

	private void dispose() {
		this.background.dispose();
		Arrays.stream(this.colors).forEach(UIColor::dispose);
		this.disposeFonts();
	}

	private void disposeFonts() {
		Arrays.stream(this.fonts).filter(font -> font != null).forEach(UIFont::dispose);
	}

	private void show() {
		if (!this.canvas.isDisposed()) {
			Optional<TGPassScore> last = TGPracticeUnderWay.getInstance(this.context).getLastScore();
			this.show(MidiPlayer.getInstance(this.context).getRest().map(rest -> TGPracticeWording.rest(rest, last, TuxGuitar::getProperty)).orElse(null));
		}
	}

	// other lines redraw it; lines after none, or none after lines, show or hide it and lay the window out again
	private void show(String[] lines) {
		if (!Arrays.equals(lines, this.lines)) {
			this.shown(lines != null);
			this.lines = lines;
			this.canvas.redraw();
		}
	}

	// shown or hidden, the window laid out again when that changes
	private void shown(boolean shown) {
		if (shown != this.canvas.isVisible()) {
			this.canvas.setVisible(shown);
			((UILayoutContainer) this.window).layout();
		}
	}

	private void paint(UIPainter painter) {
		UISize size = this.canvas.getBounds().getSize();
		painter.setBackground(this.background);
		painter.initPath(UIPainter.PATH_FILL);
		painter.addRectangle(0f, 0f, size.getWidth(), size.getHeight());
		painter.closePath();
		Optional.ofNullable(this.lines).ifPresent(lines -> this.paint(painter, lines, size));
	}

	// the lines centred across, one under another, the time left centred down
	private void paint(UIPainter painter, String[] lines, UISize size) {
		this.loadFonts(Math.min(size.getHeight(), size.getWidth() / 2f));
		float[] middles = TGRestLayout.middles(size.getHeight() / 2f, this.heights(painter, lines.length));
		for (int line = 0; line < lines.length; line++) {
			painter.setFont(this.fonts[line]);
			painter.setForeground(this.colors[line]);
			painter.drawString(lines[line], (size.getWidth() - painter.getFMWidth(lines[line])) / 2f, middles[line] + painter.getFMMiddleLine());
		}
	}

	// fonts for the unit, made again only when it changes
	private void loadFonts(float unit) {
		if (unit != this.unit) {
			this.disposeFonts();
			this.makeFonts(unit);
			this.unit = unit;
		}
	}

	// each line's font, its share of the unit, the time left's bold
	private void makeFonts(float unit) {
		for (int line = 0; line < this.fonts.length; line++) {
			this.fonts[line] = this.factory.createFont(UIFontModel.DEFAULT_NAME, Math.max(1f, unit * TGRestLayout.share(line)), line == 1, false);
		}
	}

	// the height of each of the first lines in its font
	private float[] heights(UIPainter painter, int count) {
		float[] heights = new float[count];
		for (int line = 0; line < count; line++) {
			painter.setFont(this.fonts[line]);
			heights[line] = painter.getFMHeight();
		}
		return heights;
	}

	public void processEvent(TGEvent event) {
		this.show.process();
	}
}
