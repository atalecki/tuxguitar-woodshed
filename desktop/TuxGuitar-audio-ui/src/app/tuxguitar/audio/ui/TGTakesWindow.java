package app.tuxguitar.audio.ui;

import java.time.ZoneId;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGTakeButton;
import app.tuxguitar.audio.TGTakeListening;
import app.tuxguitar.audio.TGTakesList;
import app.tuxguitar.audio.TGTakesTrack;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGDeleteTakeAction;
import app.tuxguitar.audio.action.TGListenToTakeAction;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.action.TGStopListeningAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIListBoxSelect;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The Takes window (not modal), one per TuxGuitar: an audio track's takes (TGTakesList: newest first, where each is, its
 * length, when it was recorded, its score), the track chosen in its drop-down (opened on the track at the caret when it
 * is an audio track, else the one it showed last, else the first: TGTakesTrack), and for the take chosen in the list
 * Play Alone, Play with the Song, Stop, Show Score (the Results window on that take), Use This Take, Delete and Score
 * (Score Again), each enabled as TGTakeButton says. Read again each time the song changes (an edit, undo, redo, a
 * recording, a score kept) and each time listening or a recording starts or ends. Glue only: what it shows is decided in
 * common/TuxGuitar-audio.
 */
public class TGTakesWindow extends TGTakeWindow {

	// told when listening or a recording starts or ends
	private final Runnable told = this::refreshLater;
	private UIDropDownSelect<Integer> tracks;
	private UIListBoxSelect<Integer> takes;
	private UILabel hint;
	private final Map<TGTakeButton, UIButton> buttons = new EnumMap<TGTakeButton, UIButton>(TGTakeButton.class);
	// the rows read last
	private List<TGTakesList.Row> rows = Collections.emptyList();

	private TGTakesWindow(TGContext context) {
		super(context);
	}

	public static TGTakesWindow getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTakesWindow.class.getName(), TGTakesWindow::new);
	}

	// Tools > Takes...: the audio track at the caret, else the one shown last
	public void showAtCaret(int caretTrack) {
		this.show(Optional.ofNullable(TGTakesTrack.shown(this.song(), caretTrack, this.track)).map(TGTrack::getNumber).orElse(0), 0);
	}

	protected void open() {
		UITableLayout layout = new UITableLayout();
		this.window = this.factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, true);
		this.window.setLayout(layout);
		this.window.setText(TuxGuitar.getProperty("audio.takes.title"));
		TGDialogParts.label(this.factory, this.window, 1, "audio.takes.track");
		this.tracks = this.factory.createDropDownSelect(this.window);
		this.tracks.addSelectionListener(event -> this.show(Optional.ofNullable(this.tracks.getSelectedValue()).orElse(0), 0));
		layout.set(this.tracks, 1, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false);
		this.takes = this.factory.createListBoxSelect(this.window);
		this.takes.addSelectionListener(event -> this.choose(Optional.ofNullable(this.takes.getSelectedValue()).orElse(0)));
		layout.set(this.takes, 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2, 520f, 180f, null);
		this.hint = this.factory.createLabel(this.window);
		layout.set(this.hint, 3, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		this.openButtons(layout);
		TGEditorManager.getInstance(this.context).addUpdateListener(this);
		TGTakeListening.getInstance(this.context).addWatcher(this.told);
		TGAudioSession.getInstance(this.context).addRecordingWatcher(this.told);
		this.window.addDisposeListener(event -> this.closed());
		TGDialogUtil.openDialog(this.window, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// a row of buttons under the list, in a table of their own
	private void openButtons(UITableLayout layout) {
		app.tuxguitar.ui.widget.UIPanel panel = this.factory.createPanel(this.window, false);
		panel.setLayout(new UITableLayout());
		layout.set(panel, 4, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		Map<TGTakeButton, Runnable> actions = this.actions();
		for (TGTakeButton button : TGTakeButton.values()) {
			this.buttons.put(button, TGDialogParts.button(this.factory, panel, 1, button.ordinal() + 1, button.getLabel(null), actions.get(button)));
		}
	}

	private Map<TGTakeButton, Runnable> actions() {
		Map<TGTakeButton, Runnable> actions = new EnumMap<TGTakeButton, Runnable>(TGTakeButton.class);
		actions.put(TGTakeButton.PLAY_ALONE, () -> this.listen(true));
		actions.put(TGTakeButton.PLAY_WITH_THE_SONG, () -> this.listen(false));
		actions.put(TGTakeButton.STOP, () -> new TGActionProcessor(this.context, TGStopListeningAction.NAME).process());
		actions.put(TGTakeButton.SHOW_SCORE, () -> TGScoreResultsWindow.getInstance(this.context).show(this.track, this.take));
		actions.put(TGTakeButton.USE, this::use);
		actions.put(TGTakeButton.DELETE, () -> this.onTheTake(TGDeleteTakeAction.NAME).process());
		actions.put(TGTakeButton.SCORE, () -> this.onTheTake(TGScoreTakeAction.NAME).process());
		return actions;
	}

	// an action on the take chosen of the track shown
	private TGActionProcessor onTheTake(String action) {
		TGActionProcessor processor = new TGActionProcessor(this.context, action);
		processor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, this.shownTrack());
		processor.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, this.take);
		return processor;
	}

	private void listen(boolean alone) {
		TGActionProcessor processor = this.onTheTake(TGListenToTakeAction.NAME);
		processor.setAttribute(TGListenToTakeAction.ATTRIBUTE_ALONE, alone);
		processor.process();
	}

	// the take chosen for the measures it covers
	private void use() {
		TGActionProcessor processor = this.onTheTake(TGChooseTakeAction.NAME);
		Optional.ofNullable(this.takeRow()).ifPresent(row -> {
			processor.setAttribute(TGChooseTakeAction.ATTRIBUTE_FIRST_MEASURE, row.getFirstMeasure());
			processor.setAttribute(TGChooseTakeAction.ATTRIBUTE_LAST_MEASURE, row.getLastMeasure());
			processor.process();
		});
	}

	private void closed() {
		TGEditorManager.getInstance(this.context).removeUpdateListener(this);
		TGTakeListening.getInstance(this.context).removeWatcher(this.told);
		TGAudioSession.getInstance(this.context).removeRecordingWatcher(this.told);
	}

	// read again when the song changes (an edit, undo, redo, a recording, a score kept), the caret moves, or listening
	// or a recording starts or ends
	protected void refresh() {
		TGTrack shown = TGTakesTrack.shown(this.song(), this.track);
		this.track = Optional.ofNullable(shown).map(TGTrack::getNumber).orElse(0);
		this.tracks.removeItems();
		TGTakesTrack.audioTracks(this.song()).forEach(audio -> this.tracks.addItem(new UISelectItem<Integer>(audio.getNumber() + ". " + audio.getName(), audio.getNumber())));
		this.tracks.setSelectedValue(this.track);
		this.rows = TGTakesList.of(this.song(), shown, ZoneId.systemDefault());
		this.takes.removeItems();
		this.rows.forEach(row -> this.takes.addItem(new UISelectItem<Integer>(row.getReading(), row.getNumber())));
		this.takes.setSelectedValue(this.take);
		this.hint.setText(TGTakesList.hint(shown, this.rows));
		this.choose(Optional.ofNullable(this.takeRow()).map(TGTakesList.Row::getNumber).orElse(0));
		this.window.layout();
	}

	// the take chosen in the list: what each button can do with it now
	private void choose(int take) {
		this.take = take;
		TGTakesList.Row row = this.takeRow();
		boolean recording = TGAudioSession.getInstance(this.context).isRecording();
		boolean listening = TGTakeListening.getInstance(this.context).isListening();
		this.buttons.forEach((button, widget) -> {
			widget.setText(TuxGuitar.getProperty(button.getLabel(row)));
			widget.setEnabled(button.isEnabled(row, recording, listening));
		});
	}

	// the row of the take chosen; none (null) when it is gone
	private TGTakesList.Row takeRow() {
		int index = TGTakesList.indexOf(this.rows, this.take);
		return (index >= 0 ? this.rows.get(index) : null);
	}

	private TGTrack shownTrack() {
		return TGTakesTrack.shown(this.song(), this.track);
	}

	private TGSong song() {
		return TGDocumentManager.getInstance(this.context).getSong();
	}
}
