package app.tuxguitar.practice;

/**
 * Interleaved click-up as the musician sets it, checked only when it starts (TGClickUpLadder.of): what a section is,
 * the passage (from and to, unit numbers from 1), the groups, the tempo ladder (how it is given, its start, its goal and
 * its increment), the passes of each step, whether each step has a Count In (its own, whether or not the player's Count
 * In is on) and, if so, whether one comes before every pass or only the first; and whether it adapts to the scores of
 * the passes it records (off until turned on), with the score a pass needs to make it (the score to go on, 90 until
 * changed, from 50 to 100) and how many tries in a row that miss bring a slower try (3 until changed, from 1 to 10).
 */
public class TGClickUpSettings {

	public static final int DEFAULT_START = 60;
	public static final int DEFAULT_GOAL = 100;
	public static final int DEFAULT_INCREMENT = 5;
	public static final int DEFAULT_BAR = 90;
	public static final int MIN_BAR = 50;
	public static final int MAX_BAR = 100;
	public static final int DEFAULT_MISSES = 3;
	public static final int MIN_MISSES = 1;
	public static final int MAX_MISSES = 10;

	private TGPracticeUnitKind unit = TGPracticeUnitKind.MEASURE;
	private int passageFrom = 1;
	private int passageTo = 1;
	private int measuresPerLine = TGPracticeSettings.DEFAULT_GROUP;
	private int linesPerPage = TGPracticeSettings.DEFAULT_GROUP;
	private TGTempoMode tempoMode = TGTempoMode.PERCENT;
	private int start = DEFAULT_START;
	private int goal = DEFAULT_GOAL;
	private int increment = DEFAULT_INCREMENT;
	private int passes = 1;
	private boolean countInEachStep = true;
	private boolean countInEveryPass;
	private boolean adapting;
	private int bar = DEFAULT_BAR;
	private int misses = DEFAULT_MISSES;

	public TGPracticeUnitKind getUnit() {
		return this.unit;
	}

	public void setUnit(TGPracticeUnitKind unit) {
		this.unit = unit;
	}

	public int getPassageFrom() {
		return this.passageFrom;
	}

	public void setPassageFrom(int passageFrom) {
		this.passageFrom = passageFrom;
	}

	public int getPassageTo() {
		return this.passageTo;
	}

	public void setPassageTo(int passageTo) {
		this.passageTo = passageTo;
	}

	public int getMeasuresPerLine() {
		return this.measuresPerLine;
	}

	public void setMeasuresPerLine(int measuresPerLine) {
		this.measuresPerLine = measuresPerLine;
	}

	public int getLinesPerPage() {
		return this.linesPerPage;
	}

	public void setLinesPerPage(int linesPerPage) {
		this.linesPerPage = linesPerPage;
	}

	public TGTempoMode getTempoMode() {
		return this.tempoMode;
	}

	public void setTempoMode(TGTempoMode tempoMode) {
		this.tempoMode = tempoMode;
	}

	public int getStart() {
		return this.start;
	}

	public void setStart(int start) {
		this.start = start;
	}

	public int getGoal() {
		return this.goal;
	}

	public void setGoal(int goal) {
		this.goal = goal;
	}

	public int getIncrement() {
		return this.increment;
	}

	public void setIncrement(int increment) {
		this.increment = increment;
	}

	public int getPasses() {
		return this.passes;
	}

	public void setPasses(int passes) {
		this.passes = passes;
	}

	// the ladder given anew in the mode: from 60% of the written tempo (rounded) to it, by 5, in the mode's unit; in
	// percent 60% to 100%, in bpm against the written bpm it is read against (see TGClickUpLadder.getWrittenBpm)
	public void setTempo(TGTempoMode tempoMode, int writtenBpm) {
		int written = (tempoMode == TGTempoMode.PERCENT ? DEFAULT_GOAL : writtenBpm);
		this.tempoMode = tempoMode;
		this.start = (written * DEFAULT_START + DEFAULT_GOAL / 2) / DEFAULT_GOAL;
		this.goal = written;
		this.increment = DEFAULT_INCREMENT;
	}

	public boolean isCountInEachStep() {
		return this.countInEachStep;
	}

	public void setCountInEachStep(boolean countInEachStep) {
		this.countInEachStep = countInEachStep;
	}

	public boolean isCountInEveryPass() {
		return this.countInEveryPass;
	}

	public void setCountInEveryPass(boolean countInEveryPass) {
		this.countInEveryPass = countInEveryPass;
	}

	// whether the click-up adapts to the scores of the passes it records
	public boolean isAdapting() {
		return this.adapting;
	}

	public void setAdapting(boolean adapting) {
		this.adapting = adapting;
	}

	// the score to go on: what a pass needs to make it, rounded as the app shows it
	public int getBar() {
		return this.bar;
	}

	public void setBar(int bar) {
		this.bar = bar;
	}

	// the misses before a slower try: how many tries of a step in a row that miss bring one
	public int getMisses() {
		return this.misses;
	}

	public void setMisses(int misses) {
		this.misses = misses;
	}
}
