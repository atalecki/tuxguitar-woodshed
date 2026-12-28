package app.tuxguitar.app.view.dialog.transport;

import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.practice.TGPracticeSections;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.practice.TGTempoMode;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;

/**
 * Transport > Play Mode > Interleaved Practice: what a turn plays (measures, lines, pages or beats, or in a song with
 * markers its marked sections, each from a marker to the next, the pool those its measures reach into), the units per block
 * (a turn plays a block of so many units in a row, labelled by the unit, "Measures per block"; only this mode has it,
 * not Interleaved Click-Up), the session's tempo (given in percent of the written tempo or in bpm, as Click-Up's ladder
 * is; choosing the other way gives the value anew, read against the pool's first measure; each turn's first measure
 * plays at a bpm given), the number of turns, the plays per turn (how many times back to back a turn plays its block,
 * from 1; greyed out with the interval clock, whose minutes decide that), the fixed groups
 * (measures per line, lines per page; each greyed out unless the unit chosen is made of it: measures per line for a
 * line or a page, lines per page for a page), the two rules, whether a measure's scores weigh ("Weak measures come up
 * more often": automatic weights) and how many of its last scores are averaged for it (from 1 to 10 as the settings
 * bound it, greyed out while they do not weigh), whether each turn has a Count In (interleaved practice's own,
 * whether or not Transport > Count In is on) and, right under it, whether every loop of a timed turn has one ("Count In
 * before every loop": a pass, as the session calls it); under them, the pool as a Loop Range of measures of its own
 * (every line or page they reach into; a highlight in the editor fills it as Play Mode opens). Play Mode's Start runs
 * TGTransportPractiseAction with them (a refusal shows as the app's error message). It opens with the settings of the
 * last start. With the interval clock on, the session is timed (a turn's minutes, a break's seconds, the session's
 * minutes, at least a turn's; a turn loops its block) instead of counting its turns: the fields of the one not in use
 * are greyed out; "Count In before every loop" too while a counted turn plays its block once (1 play per turn), and
 * without a Count In before each turn. The units per block go
 * from 1 to as many as the pool holds, one fewer while "No consecutive repeats" would refuse a pool of one block (on,
 * the clock off, more than 1 turn: TGPracticeSession.blockLimit, which Start agrees with); the field shows the value
 * last chosen, or the limit while that is lower, and the value chosen comes back when the limit rises again.
 */
class TGPracticePanel {

	private static final int MOST = 9999;
	private static final int MOST_PLAYS = 99;
	private static final int MOST_TURN_MINUTES = 60;
	private static final int MOST_BREAK_SECONDS = 600;
	private static final int MOST_SESSION_MINUTES = 600;

	private final TGViewContext context;
	private final TGPracticeForm form;
	private final TGLoopRange pool;
	private UIDropDownSelect<TGPracticeUnitKind> unit;
	private UISpinner unitsPerBlock;
	private UIDropDownSelect<TGTempoMode> tempoMode;
	private UISpinner tempo;
	// the mode the tempo field's value is given in, until another is chosen
	private TGTempoMode shownMode;
	private UISpinner turns;
	private UISpinner playsPerTurn;
	private UISpinner measuresPerLine;
	private UISpinner linesPerPage;
	private UICheckBox noConsecutiveRepeats;
	private UICheckBox completeCycle;
	private UICheckBox scoresWeigh;
	private UISpinner scoresAveraged;
	private UICheckBox countInEachTurn;
	private UICheckBox intervalClock;
	private UISpinner turnMinutes;
	private UISpinner breakSeconds;
	private UISpinner sessionMinutes;
	private UICheckBox countInEveryPass;
	// the units per block last chosen (at first, those of the last start), which the field shows up to its limit
	private int chosenPerBlock;
	// whether limitBlock is changing the field, so that its change is not taken for a choice (a Qt spinner reports a
	// change made in code as a selection; an SWT one does not)
	private boolean limiting;

	// its fields in the panel given, which lies in the window given; its pool the range given
	TGPracticePanel(TGViewContext context, UIWindow window, UILegendPanel panel, TGLoopRange pool) {
		this.context = context;
		this.form = new TGPracticeForm(context, window, panel);
		this.pool = pool;
	}

	void build() {
		TGPracticeSettings last = TGTransportPractiseAction.getLastSettings(this.context.getContext());
		this.unit = this.form.units(1, "transport.practice.unit", TGPracticeSections.kinds(this.song()), last.getUnit());
		this.unitsPerBlock = this.form.blockSpinner(2, last.getUnitsPerBlock(), 1, MOST);
		this.tempoMode = this.form.tempoModes(3, last.getTempoMode());
		this.tempo = this.form.spinner(4, "transport.practice.tempo", last.getTempo(), 1, MOST);
		this.turns = this.spinner(5, "transport.practice.turns", last.getTurns());
		this.playsPerTurn = this.form.spinner(6, "transport.practice.plays-per-turn", last.getPlaysPerTurn(), 1, MOST_PLAYS);
		this.measuresPerLine = this.spinner(7, "transport.practice.measures-per-line", last.getMeasuresPerLine());
		this.linesPerPage = this.spinner(8, "transport.practice.lines-per-page", last.getLinesPerPage());
		this.noConsecutiveRepeats = this.form.checkBox(9, "transport.practice.no-consecutive-repeats", last.isNoConsecutiveRepeats());
		this.completeCycle = this.form.checkBox(10, "transport.practice.complete-cycle", last.isCompleteCycle());
		this.scoresWeigh = this.form.checkBox(11, "transport.practice.scores-weigh", last.isScoresWeigh());
		this.scoresAveraged = this.form.spinner(12, "transport.practice.scores-averaged", last.getScoresAveraged(), TGPracticeSettings.MIN_SCORES_AVERAGED,
			TGPracticeSettings.MAX_SCORES_AVERAGED);
		this.countInEachTurn = this.form.checkBox(13, "transport.practice.count-in-each-turn", last.isCountInEachTurn());
		this.countInEveryPass = this.form.checkBox(14, "transport.practice.count-in-every-loop", last.isCountInEveryPass());
		this.intervalClock = this.form.checkBox(15, "transport.practice.interval-clock", last.isIntervalClock());
		this.turnMinutes = this.form.spinner(16, "transport.practice.turn-minutes", last.getTurnMinutes(), 1, MOST_TURN_MINUTES);
		this.breakSeconds = this.form.spinner(17, "transport.practice.break-seconds", last.getBreakSeconds(), 0, MOST_BREAK_SECONDS);
		this.sessionMinutes = this.form.spinner(18, "transport.practice.session-minutes", last.getSessionMinutes(), 1, MOST_SESSION_MINUTES);
		this.weighByScores();
		this.scoresWeigh.addSelectionListener(event -> this.weighByScores());
		this.shownMode = last.getTempoMode();
		this.tempoMode.addSelectionListener(event -> this.giveTempoAnew());
		this.pool.selectUnits(last.getUnit(), last.getMeasuresPerLine(), last.getLinesPerPage(), last.getPoolFrom(), last.getPoolTo());
		this.chosenPerBlock = last.getUnitsPerBlock();
		this.unitsPerBlock.addSelectionListener(event -> this.choosePerBlock());
		this.limitBlock();
		this.pool.onChange(this::limitBlock);
		this.unit.addSelectionListener(event -> this.limitBlock());
		this.measuresPerLine.addSelectionListener(event -> this.limitBlock());
		this.linesPerPage.addSelectionListener(event -> this.limitBlock());
		this.turns.addSelectionListener(event -> this.limitBlock());
		this.noConsecutiveRepeats.addSelectionListener(event -> this.limitBlock());
		this.intervalClock.addSelectionListener(event -> this.limitBlock());
		this.limitSession();
		this.turnMinutes.addSelectionListener(event -> this.limitSession());
		this.timeTheSession();
		this.intervalClock.addSelectionListener(event -> this.timeTheSession());
		this.countInEachTurn.addSelectionListener(event -> this.timeTheSession());
		this.playsPerTurn.addSelectionListener(event -> this.timeTheSession());
		this.useGroupSizes();
		this.unit.addSelectionListener(event -> this.useGroupSizes());
	}

	// the tempo given anew in the mode chosen, read against the written tempo of the pool's first measure (80% at 120 bpm
	// is 96 bpm)
	private void giveTempoAnew() {
		TGTempoMode chosen = this.tempoMode.getSelectedValue();
		int writtenBpm = this.song().getMeasureHeader(this.pool.firstMeasure() - 1).getTempo().getQuarterValue();
		this.tempo.setValue(chosen.value(this.shownMode.scale(this.tempo.getValue(), writtenBpm), writtenBpm));
		this.shownMode = chosen;
	}

	// the scores averaged in use while the scores weigh, greyed out otherwise
	private void weighByScores() {
		this.scoresAveraged.setEnabled(this.scoresWeigh.isSelected());
	}

	// the group sizes in use, the others greyed out: only those the unit chosen is made of
	private void useGroupSizes() {
		TGPracticeUnitKind kind = this.unit.getSelectedValue();
		this.measuresPerLine.setEnabled(kind.usesMeasuresPerLine());
		this.linesPerPage.setEnabled(kind.usesLinesPerPage());
	}

	// from 0, so that the session's own refusal says what is wrong with a 0
	private UISpinner spinner(int row, String key, int value) {
		return this.form.spinner(row, key, value, 0, MOST);
	}

	// a block holds from 1 unit to as many as Start accepts, as the fields set so far make it; the field shows the value
	// last chosen, or that limit while it is lower
	private void limitBlock() {
		int most = TGPracticeSession.blockLimit(this.settings(), this.song());
		this.limiting = true;
		TGPracticeForm.limit(this.unitsPerBlock, 1, most);
		this.unitsPerBlock.setValue(Math.min(this.chosenPerBlock, most));
		this.limiting = false;
	}

	// keeps the units per block the user chose, to come back once the limit rises again
	private void choosePerBlock() {
		if (!this.limiting) {
			this.chosenPerBlock = this.unitsPerBlock.getValue();
		}
	}

	private TGSong song() {
		return TGDocumentManager.getInstance(this.context.getContext()).getSong();
	}

	// a session lasts at least a turn's minutes
	private void limitSession() {
		TGPracticeForm.limit(this.sessionMinutes, this.turnMinutes.getValue(), MOST_SESSION_MINUTES);
	}

	// the interval clock's fields in use while it is on, the number of turns and the plays per turn while it is off; a
	// Count In before every loop only when a turn plays its block more than once and with one before each turn
	private void timeTheSession() {
		boolean timed = this.intervalClock.isSelected();
		this.turns.setEnabled(!timed);
		this.playsPerTurn.setEnabled(!timed);
		this.turnMinutes.setEnabled(timed);
		this.breakSeconds.setEnabled(timed);
		this.sessionMinutes.setEnabled(timed);
		this.countInEveryPass.setEnabled(this.loops(timed) && this.countInEachTurn.isSelected());
	}

	// whether a turn plays its block more than once: timed (it loops for its minutes), or more than 1 play per turn
	private boolean loops(boolean timed) {
		return (timed || this.playsPerTurn.getValue() > 1);
	}

	// the session as set, for Start
	TGPracticeSettings settings() {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setUnit(this.unit.getSelectedValue());
		settings.setUnitsPerBlock(this.unitsPerBlock.getValue());
		settings.setTempoMode(this.tempoMode.getSelectedValue());
		settings.setTempo(this.tempo.getValue());
		settings.setPool(this.pool.firstUnit(settings.getUnit(), this.measuresPerLine.getValue(), this.linesPerPage.getValue()),
			this.pool.lastUnit(settings.getUnit(), this.measuresPerLine.getValue(), this.linesPerPage.getValue()));
		settings.setTurns(this.turns.getValue());
		settings.setPlaysPerTurn(this.playsPerTurn.getValue());
		settings.setMeasuresPerLine(this.measuresPerLine.getValue());
		settings.setLinesPerPage(this.linesPerPage.getValue());
		settings.setNoConsecutiveRepeats(this.noConsecutiveRepeats.isSelected());
		settings.setCompleteCycle(this.completeCycle.isSelected());
		settings.setScoresWeigh(this.scoresWeigh.isSelected());
		settings.setScoresAveraged(this.scoresAveraged.getValue());
		settings.setCountInEachTurn(this.countInEachTurn.isSelected());
		settings.setIntervalClock(this.intervalClock.isSelected());
		settings.setTurnMinutes(this.turnMinutes.getValue());
		settings.setBreakSeconds(this.breakSeconds.getValue());
		settings.setSessionMinutes(this.sessionMinutes.getValue());
		settings.setCountInEveryPass(this.countInEveryPass.isSelected());
		return settings;
	}
}
