package app.tuxguitar.practice;

/**
 * What a turn of interleaved practice plays: a measure, a line (a fixed group of measures), a page (a fixed group of
 * lines) or a beat (one beat of a measure, the unit of its time signature), whose range is given in measures.
 */
public enum TGPracticeUnitKind {

	MEASURE("measure"), LINE("line"), PAGE("page"), BEAT("beat");

	private final String name;

	TGPracticeUnitKind(String name) {
		this.name = name;
	}

	public String getName() {
		return this.name;
	}

	// the kind a range of units of this kind is given in: its own, but measures for beats
	public TGPracticeUnitKind rangeKind() {
		return (this == BEAT ? MEASURE : this);
	}

	// whether a unit of this kind is made of the measures per line: a line's and a page's
	public boolean usesMeasuresPerLine() {
		return (this.rangeKind() != MEASURE);
	}

	// whether a unit of this kind is made of the lines per page: a page's
	public boolean usesLinesPerPage() {
		return (this == PAGE);
	}
}
