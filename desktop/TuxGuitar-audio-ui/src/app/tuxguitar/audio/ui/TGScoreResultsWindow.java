package app.tuxguitar.audio.ui;

import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.action.impl.caret.TGMoveToAction;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.component.tab.TablatureEditor;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoreResult;
import app.tuxguitar.audio.scoring.TGVerdictColour;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIListBoxSelect;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The Results window (not modal), one per TuxGuitar: a take's result as TGScoreResult reads it (the take, the score,
 * sub-scores, tuning, counts, a row per measure: choosing one takes the caret there; the verdict of the note at the
 * caret; when the tab has changed since scoring, saying so with Score Again, which scores the take again through the
 * question which tab track). While it is open the tab's notes are in their verdict's colour (green, amber, red); closing
 * it clears them. Read again each time the song or the caret changes. Glue only: what it shows is decided in
 * common/TuxGuitar-audio.
 */
public class TGScoreResultsWindow implements TGEventListener {

	private final TGContext context;
	private final UIFactory factory;
	private UIWindow window;
	private UILabel take;
	private UILabel score;
	private UILabel subScores;
	private UILabel tuning;
	private UILabel counts;
	private UILabel changed;
	private UIButton again;
	private UIListBoxSelect<Integer> measures;
	private UILabel caret;
	private final Map<TGVerdictColour, UIColor> colours = new EnumMap<TGVerdictColour, UIColor>(TGVerdictColour.class);
	// the take shown, by numbers (0: none), and its result as read last (none: gone)
	private int track;
	private int shown;
	private TGScoreResult result;

	private TGScoreResultsWindow(TGContext context) {
		this.context = context;
		this.factory = TGApplication.getInstance(context).getFactory();
	}

	public static TGScoreResultsWindow getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGScoreResultsWindow.class.getName(), TGScoreResultsWindow::new);
	}

	// the result of the take of the audio track (by numbers), the window opened when it is closed
	public void show(int track, int take) {
		this.track = track;
		this.shown = take;
		this.openWhenClosed();
		this.refresh();
	}

	// the latest result of the song (none: says so)
	public void showLatest() {
		Optional<TGScoreResult> latest = Optional.ofNullable(TGScoreResult.latest(this.song()));
		this.show(latest.map(TGScoreResult::getTrack).orElse(0), latest.map(TGScoreResult::getTake).orElse(0));
	}

	private void openWhenClosed() {
		if (this.isClosed()) {
			this.open();
		}
	}

	private boolean isClosed() {
		return (this.window == null || this.window.isDisposed());
	}

	private void open() {
		UITableLayout layout = new UITableLayout();
		this.window = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, true);
		this.window.setLayout(layout);
		this.window.setText(TuxGuitar.getProperty("audio.scoring.results.title"));
		this.take = this.label(1);
		this.score = this.label(2);
		this.subScores = this.label(3);
		this.tuning = this.label(4);
		this.counts = this.label(5);
		this.changed = this.factory.createLabel(this.window);
		layout.set(this.changed, 6, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false);
		this.again = TGDialogParts.button(this.factory, this.window, 6, 2, "audio.scoring.results.score-again", this::scoreAgain);
		this.label(7).setText(TuxGuitar.getProperty("audio.scoring.results.measures"));
		this.measures = this.factory.createListBoxSelect(this.window);
		this.measures.addSelectionListener(event -> this.goTo(this.measures.getSelectedValue()));
		layout.set(this.measures, 8, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2, 320f, 160f, null);
		this.caret = this.label(9);
		this.colours.put(TGVerdictColour.GREEN, this.factory.createColor(0, 150, 0));
		this.colours.put(TGVerdictColour.AMBER, this.factory.createColor(215, 135, 0));
		this.colours.put(TGVerdictColour.RED, this.factory.createColor(210, 0, 0));
		TGEditorManager.getInstance(this.context).addUpdateListener(this);
		this.window.addDisposeListener(event -> this.closed());
		TGDialogUtil.openDialog(this.window, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// a line of the window, across it
	private UILabel label(int row) {
		UILabel label = this.factory.createLabel(this.window);
		((UITableLayout) this.window.getLayout()).set(label, row, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		return label;
	}

	// the notes' colours cleared, the colours made for them disposed
	private void closed() {
		TGEditorManager.getInstance(this.context).removeUpdateListener(this);
		this.colour(note -> null);
		this.colours.values().forEach(UIColor::dispose);
		this.colours.clear();
	}

	private void colour(java.util.function.Function<TGNote, UIColor> colours) {
		TablatureEditor.getInstance(this.context).getTablature().setNoteColors(colours);
		TGEditorManager.getInstance(this.context).redraw();
	}

	// the song changed, or the caret moved: read again
	public void processEvent(TGEvent event) {
		TGSynchronizer.getInstance(this.context).executeLater(this::refreshWhileOpen);
	}

	private void refreshWhileOpen() {
		if (!this.window.isDisposed()) {
			this.refresh();
		}
	}

	private void refresh() {
		this.result = TGScoreResult.of(this.song(), this.track, this.shown);
		Optional.ofNullable(this.result).ifPresentOrElse(this::showResult, this::showNone);
		this.window.layout();
	}

	private void showResult(TGScoreResult result) {
		this.take.setText(TuxGuitar.getProperty("audio.scoring.results.take", new String[] {String.valueOf(this.shown), this.trackName(this.track), this.trackName(result.getTabTrack()),
			TuxGuitar.getProperty("audio.scoring.preset." + result.getScore().getPreset().toLowerCase(Locale.ROOT)), TGScoreReadings.scoredAt(result.getScore(), ZoneId.systemDefault())}));
		this.score.setText(TuxGuitar.getProperty("audio.scoring.results.score", new String[] {String.valueOf(result.score())}));
		this.subScores.setText(TuxGuitar.getProperty("audio.scoring.results.sub-scores", new String[] {String.valueOf(result.pitch()), String.valueOf(result.timing()), String.valueOf(result.length())}));
		this.tuning.setText(TuxGuitar.getProperty("audio.scoring.results.tuning", new String[] {result.tuning()}));
		this.counts.setText(TuxGuitar.getProperty("audio.scoring.results.counts", new String[] {String.valueOf(result.right()), String.valueOf(result.wrongPitch()),
			String.valueOf(result.missed()), String.valueOf(result.early()), String.valueOf(result.late()), String.valueOf(result.shortNotes()), String.valueOf(result.extra())}));
		this.changed.setText(result.hasChanged() ? TuxGuitar.getProperty("audio.scoring.results.changed") : "");
		this.again.setVisible(result.hasChanged());
		this.measures.removeItems();
		result.rows().forEach(row -> this.measures.addItem(new UISelectItem<Integer>(TuxGuitar.getProperty("audio.scoring.results.measure", new String[] {String.valueOf(row.getMeasure()), row.getReading()}), row.getMeasure())));
		this.caret.setText(this.atTheCaret(result.shown(TablatureEditor.getInstance(this.context).getTablature().getCaret().getSelectedNote())));
		this.colour(note -> this.colours.get(result.colourOf(note)));
	}

	private String atTheCaret(String shown) {
		return (shown.isEmpty() ? "" : TuxGuitar.getProperty("audio.scoring.results.caret", new String[] {shown}));
	}

	// no take shown (nothing scored yet), or its result gone: said, every other line empty, no colours
	private void showNone() {
		this.take.setText(TuxGuitar.getProperty(this.shown == 0 ? "audio.scoring.results.none" : "audio.scoring.results.gone"));
		java.util.Arrays.asList(this.score, this.subScores, this.tuning, this.counts, this.changed, this.caret).forEach(line -> line.setText(""));
		this.again.setVisible(false);
		this.measures.removeItems();
		this.colour(note -> null);
	}

	private TGSong song() {
		return TGDocumentManager.getInstance(this.context).getSong();
	}

	private Optional<TGTrack> track(int number) {
		return Optional.ofNullable(TGDocumentManager.getInstance(this.context).getSongManager().getTrack(this.song(), number));
	}

	// the track's name, else its number (a track gone)
	private String trackName(int number) {
		return this.track(number).map(TGTrack::getName).orElse(String.valueOf(number));
	}

	// the caret at the measure's first beat in the result's tab track
	private void goTo(Integer measure) {
		Optional.ofNullable(this.result).flatMap(shown -> this.track(shown.getTabTrack())).ifPresent(tab -> this.moveTo(tab, tab.getMeasure(measure - 1)));
	}

	private void moveTo(TGTrack tab, TGMeasure measure) {
		TGActionProcessor processor = new TGActionProcessor(this.context, TGMoveToAction.NAME);
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, tab);
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_MEASURE, measure);
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_BEAT, measure.getBeat(0));
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_STRING, tab.getString(1));
		processor.processOnCurrentThread();
	}

	// the take scored again, against the tab track chosen as after a recording (asked when there are several)
	private void scoreAgain() {
		TGActionProcessor processor = new TGActionProcessor(this.context, TGScoreTakeAction.NAME);
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, this.track(this.track).orElse(null));
		processor.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, this.shown);
		processor.processOnCurrentThread();
	}
}
