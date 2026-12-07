package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * A kind of unit is made of the group sizes that say what it holds: a line of measures per line, a page of those and
 * lines per page; a measure, and a beat or a
 * marked section (their ranges given in measures), of neither.
 */
public class TestPracticeUnitKind {

	// each kind with the group sizes it uses, "measure: -, line: per line, ..."
	private static String groupSizes() {
		return Arrays.stream(TGPracticeUnitKind.values()).map(kind -> kind.getName() + ": " + sizes(kind)).collect(Collectors.joining(", "));
	}

	private static String sizes(TGPracticeUnitKind kind) {
		String sizes = (kind.usesMeasuresPerLine() ? "per line" : "") + (kind.usesLinesPerPage() ? " and per page" : "");
		return (sizes.isEmpty() ? "-" : sizes);
	}

	// what any song can be practised in, with or without markers, and all a click-up's passage is made of
	@Test
	public void everyKindButAMarkedSectionIsOfASetSize() {
		assertEquals("[MEASURE, LINE, PAGE, BEAT]", TGPracticeUnitKind.sized().toString());
	}

	@Test
	public void onlyLinesAndPagesAreMadeOfGroupSizes() {
		assertEquals("measure: -, line: per line, page: per line and per page, beat: -, section: -", groupSizes());
	}
}
