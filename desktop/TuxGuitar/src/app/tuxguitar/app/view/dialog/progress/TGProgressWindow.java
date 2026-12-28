package app.tuxguitar.app.view.dialog.progress;

import java.io.IOException;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.editor.event.TGUpdateEvent;
import app.tuxguitar.editor.util.TGSyncProcessLocked;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerEvent;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.practice.progress.TGProgress;
import app.tuxguitar.practice.progress.TGProgressChartLook;
import app.tuxguitar.practice.progress.TGProgressLegend;
import app.tuxguitar.practice.progress.TGProgressMapLook;
import app.tuxguitar.practice.progress.TGProgressMark;
import app.tuxguitar.practice.progress.TGProgressSelection;
import app.tuxguitar.practice.progress.TGProgressWording;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.resource.UIPosition;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIScrollBar;
import app.tuxguitar.ui.widget.UIScrollBarPanel;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Transport > Progress...: the Progress window (not modal), one per TuxGuitar, on the practice history of the song
 * shown (lib's TGProgress, read from TGPracticeJournal). On top the song map, scrolled when it is higher than its room,
 * and its legend; under it "Whole song" and the line that sums up what is selected; then the trend chart of what is
 * selected: the whole song at first, a measure once its cell is clicked, a marker's section once its title is, the
 * whole song again by the button. A measure and a day say what they hold in a tooltip. The map averages as many scores
 * as Interleaved Practice was last started with (3 until then). It follows the song: read again when another song is
 * loaded or shown, when the song changes (an edit, a score kept, a take recorded) and when the player stops (a session
 * ends). It only reads. Glue only: what it shows is decided in lib (app.tuxguitar.practice.progress).
 */
public class TGProgressWindow implements TGEventListener {

	private static final TGLog LOG = TGLog.get(TGProgressWindow.class);
	private static final float WIDTH = 660f;
	private static final float MAP_HEIGHT = 170f;
	private static final float CHART_HEIGHT = 300f;
	// a step of the map's scroll bar: a row of cells
	private static final int STEP = 26;

	private final TGContext context;
	private final UIFactory factory;
	private final TGSyncProcessLocked refresh;
	private UIWindow window;
	private UITableLayout layout;
	private UIScrollBar scroll;
	private TGProgressCanvas map;
	private TGProgressCanvas legend;
	private TGProgressCanvas chart;
	private UIButton wholeSong;
	private UILabel summary;
	// the song shown, its progress as read last and what is selected of it
	private TGSong song;
	private TGProgress progress;
	private TGProgressSelection selection;
	// the map and the chart as painted last: what lies where
	private TGProgressMapLook mapLook;
	private TGProgressChartLook chartLook;
	private float legendHeight;

	private TGProgressWindow(TGContext context) {
		this.context = context;
		this.factory = TGApplication.getInstance(context).getFactory();
		this.refresh = new TGSyncProcessLocked(context, this::refresh);
	}

	public static TGProgressWindow getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGProgressWindow.class.getName(), TGProgressWindow::new);
	}

	// opens the window when it is closed, brings it to the front when it is open; read again either way
	public void show() {
		this.read();
		if (this.isClosed()) {
			this.open();
		} else {
			this.window.moveToTop();
		}
		this.showSelection();
	}

	private boolean isClosed() {
		return (this.window == null || this.window.isDisposed());
	}

	private void open() {
		this.layout = new UITableLayout();
		this.window = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, true);
		this.window.setLayout(this.layout);
		this.window.setText(TuxGuitar.getProperty("transport.progress.title"));
		this.openMap();
		this.legend = new TGProgressCanvas(this.context, this.factory, this.window, this::legend);
		this.legendHeight = TGProgressLegend.of(TuxGuitar::getProperty, text -> 0, WIDTH).getHeight();
		this.layout.set(this.legend.getControl(), 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_TOP, true, false, 1, 2, WIDTH, this.legendHeight, null);
		this.wholeSong = this.factory.createButton(this.window);
		this.wholeSong.setText(TuxGuitar.getProperty("transport.progress.whole-song"));
		this.wholeSong.addSelectionListener(event -> this.select(this.progress.song()));
		this.layout.set(this.wholeSong, 3, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, false);
		this.summary = this.factory.createLabel(this.window);
		this.layout.set(this.summary, 3, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false);
		this.chart = new TGProgressCanvas(this.context, this.factory, this.window, this::chart);
		this.chart.getControl().addMouseMoveListener(event -> this.chart.setTip(this.dayTip(event.getPosition())));
		this.layout.set(this.chart.getControl(), 4, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2, WIDTH, CHART_HEIGHT, null);
		this.listen();
		TGDialogUtil.openDialog(this.window, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// the map in a panel with a scroll bar of its own
	private void openMap() {
		UIScrollBarPanel panel = this.factory.createScrollBarPanel(this.window, true, false, true);
		UITableLayout panelLayout = new UITableLayout(0f);
		panel.setLayout(panelLayout);
		this.layout.set(panel, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2, WIDTH, MAP_HEIGHT, null);
		this.map = new TGProgressCanvas(this.context, this.factory, panel, this::map);
		panelLayout.set(this.map.getControl(), 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 1, null, null, 0f);
		this.map.getControl().addMouseUpListener(event -> this.click(event.getPosition()));
		this.map.getControl().addMouseMoveListener(event -> this.map.setTip(this.cellTip(event.getPosition())));
		this.scroll = panel.getVScroll();
		this.scroll.setIncrement(STEP);
		this.scroll.addSelectionListener(event -> this.map.setScroll(this.scroll.getValue()));
	}

	private void listen() {
		TGEditorManager editor = TGEditorManager.getInstance(this.context);
		MidiPlayer player = MidiPlayer.getInstance(this.context);
		editor.addUpdateListener(this);
		player.addListener(this);
		this.window.addDisposeListener(event -> {
			editor.removeUpdateListener(this);
			player.removeListener(this);
		});
	}

	// read again when the song may have changed or been practised: any update but the caret's moves while the song
	// stays (a move to another song's tab shows that song), and the player stopping
	public void processEvent(TGEvent event) {
		if (this.tellsOfPractice(event) || this.tellsOfTheSong(event)) {
			this.refresh.process();
		}
	}

	private boolean tellsOfPractice(TGEvent event) {
		return (MidiPlayerEvent.EVENT_TYPE.equals(event.getEventType()) && Integer.valueOf(MidiPlayerEvent.NOTIFY_STOPPED).equals(event.getAttribute(MidiPlayerEvent.PROPERTY_NOTIFICATION_TYPE)));
	}

	private boolean tellsOfTheSong(TGEvent event) {
		if (!TGUpdateEvent.EVENT_TYPE.equals(event.getEventType())) {
			return false;
		}
		return (!Integer.valueOf(TGUpdateEvent.SELECTION).equals(event.getAttribute(TGUpdateEvent.PROPERTY_UPDATE_MODE)) || this.shownSong() != this.song);
	}

	private TGSong shownSong() {
		return TGDocumentManager.getInstance(this.context).getSong();
	}

	private void refresh() {
		if (!this.isClosed()) {
			this.read();
			this.showSelection();
		}
	}

	// the song's history as it is now; another song is shown whole
	private void read() {
		TGSong shown = this.shownSong();
		this.progress = TGProgress.of(shown, this.history(shown), TGTransportPractiseAction.getLastSettings(this.context).getScoresAveraged(), ZoneId.systemDefault());
		this.selection = (shown == this.song ? this.progress.keep(this.selection) : this.progress.song());
		this.song = shown;
	}

	// a history that cannot be read shows as none, with a warning in the log
	private TGPracticeHistory history(TGSong shown) {
		try {
			return TGPracticeJournal.getInstance(this.context).read(shown);
		} catch (IOException failed) {
			LOG.warn("the practice history was not read, Progress shows none: " + failed.getMessage(), failed);
			return TGPracticeHistory.EMPTY;
		}
	}

	private void select(TGProgressSelection selected) {
		this.selection = selected;
		this.showSelection();
	}

	private void showSelection() {
		this.summary.setText(TGProgressWording.summary(this.selection, this.progress.trend(this.selection), TuxGuitar::getProperty));
		this.wholeSong.setEnabled(!this.selection.equals(this.progress.song()));
		this.window.layout();
		this.map.getControl().redraw();
		this.chart.getControl().redraw();
	}

	// the map at the canvas' width, its scroll bar reaching as far as the map is higher than the canvas
	private List<TGProgressMark> map(float width, float height, ToDoubleFunction<String> textWidth) {
		this.mapLook = TGProgressMapLook.of(this.progress.getMap(), this.selection, width, textWidth);
		this.scroll.setMaximum(Math.max(Math.round(this.mapLook.getHeight()), Math.round(height)));
		this.scroll.setThumb(Math.round(height));
		if (this.map.getScroll() > this.scroll.getMaximum() - this.scroll.getThumb()) {
			TGSynchronizer.getInstance(this.context).executeLater(this::scrollBack);
		}
		return this.mapLook.getMarks();
	}

	// a map scrolled further than it now reaches (the window grew, the song got shorter) comes back to its end
	private void scrollBack() {
		if (!this.isClosed()) {
			this.scroll.setValue(Math.max(0, this.scroll.getMaximum() - this.scroll.getThumb()));
			this.map.setScroll(this.scroll.getValue());
		}
	}

	// the legend at the canvas' width; given the height it needs when that is another (its entries go on in a next row)
	private List<TGProgressMark> legend(float width, float height, ToDoubleFunction<String> textWidth) {
		TGProgressLegend look = TGProgressLegend.of(TuxGuitar::getProperty, textWidth, width);
		if (look.getHeight() != this.legendHeight) {
			this.legendHeight = look.getHeight();
			TGSynchronizer.getInstance(this.context).executeLater(this::fitLegend);
		}
		return look.getMarks();
	}

	private void fitLegend() {
		if (!this.isClosed()) {
			this.layout.set(this.legend.getControl(), UITableLayout.PACKED_HEIGHT, this.legendHeight);
			this.window.layout();
		}
	}

	private List<TGProgressMark> chart(float width, float height, ToDoubleFunction<String> textWidth) {
		this.chartLook = TGProgressChartLook.of(this.progress.trend(this.selection), width, height, TuxGuitar::getProperty, textWidth);
		return this.chartLook.getMarks();
	}

	// a click on a cell selects its measure, on a title its section
	private void click(UIPosition at) {
		Optional.ofNullable(this.mapLook).flatMap(look -> look.at(at.getX(), at.getY() + this.map.getScroll())).ifPresent(this::select);
	}

	private String cellTip(UIPosition at) {
		return Optional.ofNullable(this.mapLook).flatMap(look -> look.cellAt(at.getX(), at.getY() + this.map.getScroll()))
			.map(cell -> TGProgressWording.cell(cell, TuxGuitar::getProperty)).orElse(null);
	}

	private String dayTip(UIPosition at) {
		return Optional.ofNullable(this.chartLook).flatMap(look -> look.dayAt(at.getX())).map(day -> TGProgressWording.day(day, TuxGuitar::getProperty)).orElse(null);
	}
}
