package app.tuxguitar.app.view.dialog.transport;

import java.util.OptionalInt;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TGEditorManager;
import app.tuxguitar.editor.action.transport.TGArmedTracks;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.util.TGSyncProcessLocked;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGTempoMode;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;

/**
 * Transport > Play Mode > Interleaved Click-Up: what a section is (a measure, a line, a page), the fixed groups, how
 * the tempo ladder is given (percent of the written tempo, or bpm), its start, goal and increment, the passes of each
 * step, whether each step has a Count In (the click-up's own, whether or not Transport > Count In is on) and,
 * if so, whether one comes before every pass (greyed out without one before each step); whether it adapts to my scores,
 * with its score to go on (50 to 100) and the misses before a slower try (1 to 10), greyed out unless it adapts;
 * "Adapt to my scores" itself greyed out, and off, while no track is armed (TGClickUpLadder.canAdapt of TGArmedTracks;
 * anew as a track is armed or disarmed); under them, how many steps that
 * makes; the passage is a Loop Range of measures of its own, under them (every line or page they reach into; a highlight
 * in the editor fills it as Play Mode opens). Play Mode's Start runs
 * TGTransportClickUpAction with them (a refusal shows as the app's error message). It opens with the settings of the
 * last start. The fields stop a value the click-up could not play: the ladder starts at 1 or more, its goal not below
 * its start, its increment and the passes 1 or more; the group sizes 1 or more, each greyed out unless the kind is made of it. Choosing another tempo unit gives
 * the ladder anew in it (TGClickUpSettings.setTempo).
 */
class TGClickUpPanel {

	private static final int MOST = 9999;

	private final TGViewContext context;
	private final TGPracticeForm form;
	private final TGLoopRange passage;
	private UIDropDownSelect<TGPracticeUnitKind> unit;
	private UISpinner measuresPerLine;
	private UISpinner linesPerPage;
	private UIDropDownSelect<TGTempoMode> tempoMode;
	private UISpinner start;
	private UISpinner goal;
	private UISpinner increment;
	private UISpinner passes;
	private UICheckBox countInEachStep;
	private UICheckBox countInEveryPass;
	private UICheckBox adapt;
	private UISpinner bar;
	private UISpinner misses;
	private UILabel steps;

	// its fields in the panel given, which lies in the window given; its passage the range given
	TGClickUpPanel(TGViewContext context, UIWindow window, UILegendPanel panel, TGLoopRange passage) {
		this.context = context;
		this.form = new TGPracticeForm(context, window, panel);
		this.passage = passage;
	}

	void build() {
		TGClickUpSettings last = TGTransportClickUpAction.getLastSettings(this.context.getContext());
		this.unit = this.form.units(1, "transport.click-up.unit", TGPracticeUnitKind.sized(), last.getUnit());
		this.measuresPerLine = this.spinner(2, "transport.practice.measures-per-line", last.getMeasuresPerLine());
		this.linesPerPage = this.spinner(3, "transport.practice.lines-per-page", last.getLinesPerPage());
		this.tempoMode = this.form.tempoModes(4, last.getTempoMode());
		this.start = this.spinner(5, "transport.click-up.start", last.getStart());
		this.goal = this.spinner(6, "transport.click-up.goal", last.getGoal());
		this.increment = this.spinner(7, "transport.click-up.increment", last.getIncrement());
		this.passes = this.spinner(8, "transport.click-up.passes", last.getPasses());
		this.countInEachStep = this.form.checkBox(9, "transport.click-up.count-in-each-step", last.isCountInEachStep());
		this.countInEveryPass = this.form.checkBox(10, "transport.practice.count-in-every-pass", last.isCountInEveryPass());
		this.adapt = this.form.checkBox(11, "transport.click-up.adapt", last.isAdapting());
		this.bar = this.form.spinner(12, "transport.click-up.bar", last.getBar(), TGClickUpSettings.MIN_BAR, TGClickUpSettings.MAX_BAR);
		this.misses = this.form.spinner(13, "transport.click-up.misses", last.getMisses(), TGClickUpSettings.MIN_MISSES, TGClickUpSettings.MAX_MISSES);
		this.steps = this.form.text(14);
		this.passage.selectUnits(last.getUnit(), last.getMeasuresPerLine(), last.getLinesPerPage(), last.getPassageFrom(), last.getPassageTo());
		this.limit();
		this.passage.onChange(this::limit);
		this.unit.addSelectionListener(event -> this.limit());
		this.countInEachStep.addSelectionListener(event -> this.limit());
		this.adapt.addSelectionListener(event -> this.limit());
		this.followArming();
		this.tempoMode.addSelectionListener(event -> this.giveTempoAnew());
		for (UISpinner field : new UISpinner[] {this.measuresPerLine, this.linesPerPage, this.start, this.goal, this.increment, this.passes}) {
			field.addSelectionListener(event -> this.limit());
		}
	}

	// from 1, which every field of it needs
	private UISpinner spinner(int row, String key, int value) {
		return this.form.spinner(row, key, value, 1, MOST);
	}

	private TGSong song() {
		return TGDocumentManager.getInstance(this.context.getContext()).getSong();
	}

	// each field's bounds as the others set them, the group sizes in use, and the steps the settings make
	private void limit() {
		TGPracticeUnitKind kind = this.unit.getSelectedValue();
		TGPracticeForm.limit(this.goal, this.start.getValue(), MOST);
		this.measuresPerLine.setEnabled(kind.usesMeasuresPerLine());
		this.linesPerPage.setEnabled(kind.usesLinesPerPage());
		this.countInEveryPass.setEnabled(this.countInEachStep.isSelected());
		this.limitAdapting();
		this.steps.setText(steps(this.settings(), song()));
		this.form.layout();
	}

	// "Adapt to my scores" only with a track armed, off without one; the score to go on and the misses only while it is on
	private void limitAdapting() {
		boolean adaptable = TGClickUpLadder.canAdapt(TGArmedTracks.getInstance(this.context.getContext()).count(song()));
		this.adapt.setEnabled(adaptable);
		this.adapt.setSelected(adaptable && this.adapt.isSelected());
		this.bar.setEnabled(this.adapt.isSelected());
		this.misses.setEnabled(this.adapt.isSelected());
	}

	// a track armed or disarmed while the panel is open (an update) limits the fields anew, until the panel goes
	private void followArming() {
		TGSyncProcessLocked limit = new TGSyncProcessLocked(this.context.getContext(), this::limitShown);
		TGEventListener updated = event -> limit.process();
		TGEditorManager editor = TGEditorManager.getInstance(this.context.getContext());
		editor.addUpdateListener(updated);
		this.adapt.addDisposeListener(event -> editor.removeUpdateListener(updated));
	}

	private void limitShown() {
		if (!this.adapt.isDisposed()) {
			this.limit();
		}
	}

	// "23 steps" ("1 step"), or why the settings cannot be played
	private static String steps(TGClickUpSettings settings, TGSong song) {
		try {
			return steps(TGClickUpLadder.of(settings, song).getSteps().size());
		} catch (TGPracticeRefusal refusal) {
			return refusal.getMessage();
		}
	}

	private static String steps(int count) {
		return TuxGuitar.getProperty((count == 1 ? "transport.click-up.one-step" : "transport.click-up.steps"), new String[] {String.valueOf(count)});
	}

	// the ladder given anew in the unit chosen, against the written tempo of the passage's first measure (settings that
	// cannot be played keep it as it is: the read-out says why)
	private void giveTempoAnew() {
		TGClickUpSettings settings = this.settings();
		writtenBpm(settings, song()).ifPresent(written -> this.giveTempo(settings, written));
		this.limit();
	}

	private static OptionalInt writtenBpm(TGClickUpSettings settings, TGSong song) {
		try {
			return OptionalInt.of(TGClickUpLadder.of(settings, song).getWrittenBpm());
		} catch (TGPracticeRefusal refusal) {
			return OptionalInt.empty();
		}
	}

	// the goal's least lowered first, so that it can take a goal below the start before
	private void giveTempo(TGClickUpSettings settings, int writtenBpm) {
		settings.setTempo(settings.getTempoMode(), writtenBpm);
		this.start.setValue(settings.getStart());
		TGPracticeForm.limit(this.goal, settings.getStart(), MOST);
		this.goal.setValue(settings.getGoal());
		this.increment.setValue(settings.getIncrement());
	}

	// the click-up as set, for Start
	TGClickUpSettings settings() {
		TGClickUpSettings settings = new TGClickUpSettings();
		settings.setUnit(this.unit.getSelectedValue());
		settings.setPassageFrom(this.passage.firstUnit(settings.getUnit(), this.measuresPerLine.getValue(), this.linesPerPage.getValue()));
		settings.setPassageTo(this.passage.lastUnit(settings.getUnit(), this.measuresPerLine.getValue(), this.linesPerPage.getValue()));
		settings.setMeasuresPerLine(this.measuresPerLine.getValue());
		settings.setLinesPerPage(this.linesPerPage.getValue());
		settings.setTempoMode(this.tempoMode.getSelectedValue());
		settings.setStart(this.start.getValue());
		settings.setGoal(this.goal.getValue());
		settings.setIncrement(this.increment.getValue());
		settings.setPasses(this.passes.getValue());
		settings.setCountInEachStep(this.countInEachStep.isSelected());
		settings.setCountInEveryPass(this.countInEveryPass.isSelected());
		settings.setAdapting(this.adapt.isSelected());
		settings.setBar(this.bar.getValue());
		settings.setMisses(this.misses.getValue());
		return settings;
	}
}
