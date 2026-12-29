package app.tuxguitar.audio.ui;

import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.action.impl.caret.TGMoveToAction;
import app.tuxguitar.app.view.component.tab.TablatureEditor;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGSessionSummary;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoreResult;
import app.tuxguitar.audio.scoring.TGVerdictColour;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIListBoxSelect;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The Results window (not modal), one per TuxGuitar: a take's result as TGScoreResult reads it (the take, the score,
 * sub-scores, tuning, counts, a row per measure: choosing one takes the caret there; the verdict of the note at the
 * caret; when the tab has changed since scoring, saying so with Score Again, which scores the take again through the
 * question which tab track). While it is open the tab's notes are in their verdict's colour (green, amber, red); closing
 * it clears them. Listen opens the Takes window on that take. Read again each time the song or the caret changes. When a
 * practice session that recorded has kept its best takes it opens on the session's summary instead (TGSessionSummary:
 * a row per section, its passes, average and best; choosing one takes the caret to the section's first measure in the
 * tab track scored against; Open Takes opens the Takes window on the track recorded), until a take is shown again. Glue only: what it shows is decided in common/TuxGuitar-audio.
 */
public class TGScoreResultsWindow extends TGTakeWindow {

	private UILabel takeLine;
	private UILabel score;
	private UILabel subScores;
	private UILabel tuning;
	private UILabel counts;
	private UILabel changed;
	private UIButton again;
	private UILabel rowsHeading;
	private UIListBoxSelect<Integer> measures;
	private UILabel caret;
	private UIButton listen;
	private final Map<TGVerdictColour, UIColor> colours = new EnumMap<TGVerdictColour, UIColor>(TGVerdictColour.class);
	// the take's result as read last (none: gone, or a session shown)
	private TGScoreResult result;
	// the summary of the practice session shown; none: a take is shown
	private TGSessionSummary session;

	private TGScoreResultsWindow(TGContext context) {
		super(context);
	}

	public static TGScoreResultsWindow getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGScoreResultsWindow.class.getName(), TGScoreResultsWindow::new);
	}

	// the take of the audio track (by numbers), no session's summary
	public void show(int track, int take) {
		this.session = null;
		super.show(track, take);
	}

	// the summary of a practice session that recorded, once its takes are kept
	public void showSession(TGSessionSummary summary) {
		this.session = summary;
		super.show(summary.getAudioTrack(), 0);
		this.refreshToFit();
	}

	// the latest result of the song (none: says so)
	public void showLatest() {
		Optional<TGScoreResult> latest = Optional.ofNullable(TGScoreResult.latest(this.song()));
		this.show(latest.map(TGScoreResult::getTrack).orElse(0), latest.map(TGScoreResult::getTake).orElse(0));
	}

	protected void open() {
		UITableLayout layout = new UITableLayout();
		this.window = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, true);
		this.window.setLayout(layout);
		this.window.setText(TuxGuitar.getProperty("audio.scoring.results.title"));
		this.takeLine = this.label(1);
		this.score = this.label(2);
		this.subScores = this.label(3);
		this.tuning = this.label(4);
		this.counts = this.label(5);
		this.changed = this.factory.createLabel(this.window);
		layout.set(this.changed, 6, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false);
		this.again = TGDialogParts.button(this.factory, this.window, 6, 2, "audio.scoring.results.score-again", this::scoreAgain);
		this.rowsHeading = this.label(7);
		this.measures = this.factory.createListBoxSelect(this.window);
		this.measures.addSelectionListener(event -> this.goTo(this.measures.getSelectedValue()));
		layout.set(this.measures, 8, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2, 320f, 160f, null);
		this.caret = this.label(9);
		this.listen = TGDialogParts.button(this.factory, this.window, 10, 2, "audio.scoring.results.listen", () -> TGTakesWindow.getInstance(this.context).show(this.track, this.take));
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

	protected void refresh() {
		this.result = (this.session == null ? TGScoreResult.of(this.song(), this.track, this.take) : null);
		Optional.ofNullable(this.session).ifPresentOrElse(this::showSummary, () -> Optional.ofNullable(this.result).ifPresentOrElse(this::showResult, this::showNone));
		this.window.layout();
	}

	// the session's rows, the other lines empty, no colours
	private void showSummary(TGSessionSummary summary) {
		this.clear("audio.scoring.results.session");
		this.offerTakes("audio.scoring.results.open-takes");
		this.rowsHeading.setText(TuxGuitar.getProperty("audio.scoring.results.sections"));
		summary.getRows().forEach(row -> this.measures.addItem(new UISelectItem<Integer>(row.read(TuxGuitar::getProperty), row.getPlan().getFirstMeasure())));
	}

	private void showResult(TGScoreResult result) {
		this.takeLine.setText(TuxGuitar.getProperty("audio.scoring.results.take", new String[] {String.valueOf(this.take), this.trackName(this.track), this.trackName(result.getTabTrack()),
			TuxGuitar.getProperty("audio.scoring.preset." + result.getScore().getPreset().toLowerCase(Locale.ROOT)), TGScoreReadings.scoredAt(result.getScore(), ZoneId.systemDefault())}));
		this.score.setText(TuxGuitar.getProperty("audio.scoring.results.score", new String[] {String.valueOf(result.score())}));
		this.subScores.setText(TuxGuitar.getProperty("audio.scoring.results.sub-scores", new String[] {String.valueOf(result.pitch()), String.valueOf(result.timing()), String.valueOf(result.length())}));
		this.tuning.setText(TuxGuitar.getProperty("audio.scoring.results.tuning", new String[] {result.tuning()}));
		this.counts.setText(TuxGuitar.getProperty("audio.scoring.results.counts", new String[] {String.valueOf(result.right()), String.valueOf(result.wrongPitch()),
			String.valueOf(result.missed()), String.valueOf(result.early()), String.valueOf(result.late()), String.valueOf(result.shortNotes()), String.valueOf(result.extra())}));
		this.changed.setText(result.hasChanged() ? TuxGuitar.getProperty("audio.scoring.results.changed") : "");
		this.again.setVisible(result.hasChanged());
		this.offerTakes("audio.scoring.results.listen");
		this.rowsHeading.setText(TuxGuitar.getProperty("audio.scoring.results.measures"));
		this.measures.removeItems();
		result.rows().forEach(row -> this.measures.addItem(new UISelectItem<Integer>(TuxGuitar.getProperty("audio.scoring.results.measure", new String[] {String.valueOf(row.getMeasure()), row.getReading()}), row.getMeasure())));
		this.caret.setText(this.atTheCaret(result.shown(TablatureEditor.getInstance(this.context).getTablature().getCaret().getSelectedNote())));
		this.colour(note -> this.colours.get(result.colourOf(note)));
	}

	// the button that opens the Takes window, named so
	private void offerTakes(String name) {
		this.listen.setText(TuxGuitar.getProperty(name));
		this.listen.setVisible(true);
	}

	private String atTheCaret(String shown) {
		return (shown.isEmpty() ? "" : TuxGuitar.getProperty("audio.scoring.results.caret", new String[] {shown}));
	}

	// no take shown (nothing scored yet), or its result gone: said, every other line empty, no colours
	private void showNone() {
		this.clear(this.take == 0 ? "audio.scoring.results.none" : "audio.scoring.results.gone");
		this.rowsHeading.setText(TuxGuitar.getProperty("audio.scoring.results.measures"));
	}

	// the first line said by the message, every other line and the rows empty, no colours
	private void clear(String said) {
		this.takeLine.setText(TuxGuitar.getProperty(said));
		java.util.Arrays.asList(this.score, this.subScores, this.tuning, this.counts, this.changed, this.caret).forEach(line -> line.setText(""));
		this.again.setVisible(false);
		this.listen.setVisible(false);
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

	// the caret at the measure's first beat in the tab track of the result, or of the session, shown
	private void goTo(Integer measure) {
		this.tabTrack().flatMap(this::track).ifPresent(tab -> this.moveTo(tab, tab.getMeasure(measure - 1)));
	}

	// the number of the tab track scored against; none with nothing shown
	private Optional<Integer> tabTrack() {
		if (this.session != null) {
			return Optional.of(this.session.getTabTrack());
		}
		return Optional.ofNullable(this.result).map(TGScoreResult::getTabTrack);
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
		processor.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, this.take);
		processor.processOnCurrentThread();
	}
}
