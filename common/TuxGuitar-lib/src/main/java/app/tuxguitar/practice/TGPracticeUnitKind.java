package app.tuxguitar.practice;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What a turn of interleaved practice plays: a measure, a line (a fixed group of measures), a page (a fixed group of
 * lines), a beat (one beat of a measure, the unit of its time signature) or a marked section (from a marker to the
 * next, as long as it is written: TGPracticeSections); the range of beats and of sections is given in measures.
 */
public enum TGPracticeUnitKind {

	MEASURE("measure"), LINE("line"), PAGE("page"), BEAT("beat"), SECTION("section");

	private final String name;

	TGPracticeUnitKind(String name) {
		this.name = name;
	}

	// the kinds whose units are of a set size, which any song has: every kind but a marked section
	public static List<TGPracticeUnitKind> sized() {
		return Arrays.stream(values()).filter(kind -> kind != SECTION).collect(Collectors.toList());
	}

	public String getName() {
		return this.name;
	}

	// the kind a range of units of this kind is given in: its own, but measures for beats and for sections
	public TGPracticeUnitKind rangeKind() {
		return (this == LINE || this == PAGE ? this : MEASURE);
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
