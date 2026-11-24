package app.tuxguitar.app.view.dialog.transport;

import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.practice.TGPracticeGrouping;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;

/**
 * Transport > Play Mode > Interleaved Practice: what a turn plays (measures, lines, pages or beats), the pool (from, to),
 * the units per block (a turn plays a block of so many units in a row, labelled by the unit, "Measures per block"; only
 * this mode has it, not Interleaved Click-Up), the number of turns, the fixed groups
 * (measures per line, lines per page), the two rules and whether each turn has a Count In (interleaved practice's own,
 * whether or not Transport > Count In is on); Play Mode's Start runs TGTransportPractiseAction with them (a refusal
 * shows as the app's error message). It opens with the settings of the last start. The pool's fields cannot go past the song's last
 * unit of the kind chosen (for beats, its last measure: a pool of beats is given in measures, and the pool's labels say
 * so). With the interval clock on, the session is timed (a turn's minutes, a break's seconds, the session's minutes, at
 * least a turn's, and a Count In before every pass or not) instead of counting its turns: the fields of the one not in
 * use are greyed out, and "Count In before every pass" too without a Count In before each turn. The units per block go
 * from 1 to as many as the pool holds, one fewer while "No consecutive repeats" would refuse a pool of one block (on,
 * the clock off, more than 1 turn: TGPracticeSession.blockLimit, which Start agrees with); the field shows the value
 * last chosen, or the limit while that is lower, and the value chosen comes back when the limit rises again.
 */
class TGPracticePanel {

	private static final int MOST = 9999;
	private static final int MOST_TURN_MINUTES = 60;
	private static final int MOST_BREAK_SECONDS = 600;
	private static final int MOST_SESSION_MINUTES = 600;

	private final TGViewContext context;
	private final TGPracticeForm form;
	private UIDropDownSelect<TGPracticeUnitKind> unit;
	private UISpinner from;
	private UISpinner to;
	private UISpinner unitsPerBlock;
	private UISpinner turns;
	private UISpinner measuresPerLine;
	private UISpinner linesPerPage;
	private UICheckBox noConsecutiveRepeats;
	private UICheckBox completeCycle;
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

	// its fields in the panel given, which lies in the window given
	TGPracticePanel(TGViewContext context, UIWindow window, UILegendPanel panel) {
		this.context = context;
		this.form = new TGPracticeForm(context, window, panel);
	}

	void build() {
		TGPracticeSettings last = TGTransportPractiseAction.getLastSettings(this.context.getContext());
		this.unit = this.form.units(1, "transport.practice.unit", last.getUnit());
		this.from = this.form.rangeSpinner(2, "transport.practice.pool-from", last.getPoolFrom(), 0, MOST);
		this.to = this.form.rangeSpinner(3, "transport.practice.pool-to", last.getPoolTo(), 0, MOST);
		this.unitsPerBlock = this.form.blockSpinner(4, last.getUnitsPerBlock(), 1, MOST);
		this.turns = this.spinner(5, "transport.practice.turns", last.getTurns());
		this.measuresPerLine = this.spinner(6, "transport.practice.measures-per-line", last.getMeasuresPerLine());
		this.linesPerPage = this.spinner(7, "transport.practice.lines-per-page", last.getLinesPerPage());
		this.noConsecutiveRepeats = this.form.checkBox(8, "transport.practice.no-consecutive-repeats", last.isNoConsecutiveRepeats());
		this.completeCycle = this.form.checkBox(9, "transport.practice.complete-cycle", last.isCompleteCycle());
		this.countInEachTurn = this.form.checkBox(10, "transport.practice.count-in-each-turn", last.isCountInEachTurn());
		this.intervalClock = this.form.checkBox(11, "transport.practice.interval-clock", last.isIntervalClock());
		this.turnMinutes = this.form.spinner(12, "transport.practice.turn-minutes", last.getTurnMinutes(), 1, MOST_TURN_MINUTES);
		this.breakSeconds = this.form.spinner(13, "transport.practice.break-seconds", last.getBreakSeconds(), 0, MOST_BREAK_SECONDS);
		this.sessionMinutes = this.form.spinner(14, "transport.practice.session-minutes", last.getSessionMinutes(), 1, MOST_SESSION_MINUTES);
		this.countInEveryPass = this.form.checkBox(15, "transport.practice.count-in-every-pass", last.isCountInEveryPass());
		this.chosenPerBlock = last.getUnitsPerBlock();
		this.unitsPerBlock.addSelectionListener(event -> this.choosePerBlock());
		this.limitPool();
		this.unit.addSelectionListener(event -> this.limitPool());
		this.measuresPerLine.addSelectionListener(event -> this.limitPool());
		this.linesPerPage.addSelectionListener(event -> this.limitPool());
		this.from.addSelectionListener(event -> this.limitBlock());
		this.to.addSelectionListener(event -> this.limitBlock());
		this.turns.addSelectionListener(event -> this.limitBlock());
		this.noConsecutiveRepeats.addSelectionListener(event -> this.limitBlock());
		this.intervalClock.addSelectionListener(event -> this.limitBlock());
		this.limitSession();
		this.turnMinutes.addSelectionListener(event -> this.limitSession());
		this.timeTheSession();
		this.intervalClock.addSelectionListener(event -> this.timeTheSession());
		this.countInEachTurn.addSelectionListener(event -> this.timeTheSession());
	}

	// from 0, so that the session's own refusal says what is wrong with a 0
	private UISpinner spinner(int row, String key, int value) {
		return this.form.spinner(row, key, value, 0, MOST);
	}

	// the pool cannot reach past the song's last unit of the kind chosen, as the group sizes set make it; nor a block
	// hold more than Start accepts
	private void limitPool() {
		int most = TGPracticeGrouping.poolLimit(this.unit.getSelectedValue(), this.measuresPerLine.getValue(), this.linesPerPage.getValue(), this.song().countMeasureHeaders());
		TGPracticeForm.limit(this.from, 0, most);
		TGPracticeForm.limit(this.to, 0, most);
		this.limitBlock();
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

	// the interval clock's fields in use while it is on, the number of turns while it is off; a Count In before every
	// pass only with one before each turn
	private void timeTheSession() {
		boolean timed = this.intervalClock.isSelected();
		this.turns.setEnabled(!timed);
		this.turnMinutes.setEnabled(timed);
		this.breakSeconds.setEnabled(timed);
		this.sessionMinutes.setEnabled(timed);
		this.countInEveryPass.setEnabled(timed && this.countInEachTurn.isSelected());
	}

	// the session as set, for Start
	TGPracticeSettings settings() {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setUnit(this.unit.getSelectedValue());
		settings.setUnitsPerBlock(this.unitsPerBlock.getValue());
		settings.setPool(this.from.getValue(), this.to.getValue());
		settings.setTurns(this.turns.getValue());
		settings.setMeasuresPerLine(this.measuresPerLine.getValue());
		settings.setLinesPerPage(this.linesPerPage.getValue());
		settings.setNoConsecutiveRepeats(this.noConsecutiveRepeats.isSelected());
		settings.setCompleteCycle(this.completeCycle.isSelected());
		settings.setCountInEachTurn(this.countInEachTurn.isSelected());
		settings.setIntervalClock(this.intervalClock.isSelected());
		settings.setTurnMinutes(this.turnMinutes.getValue());
		settings.setBreakSeconds(this.breakSeconds.getValue());
		settings.setSessionMinutes(this.sessionMinutes.getValue());
		settings.setCountInEveryPass(this.countInEveryPass.isSelected());
		return settings;
	}
}
