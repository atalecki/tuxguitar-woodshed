package app.tuxguitar.practice.history;

/** What the entries of a practice history check of their parts, where they are made. */
final class TGHistoryChecks {

	private TGHistoryChecks() {
	}

	// refuses a count below 1 (measures, tracks, percents and milliseconds count from 1)
	static void atLeastOne(String name, long value) {
		if (value < 1) {
			throw new IllegalArgumentException("The " + name + " is at least 1: " + value);
		}
	}

	// the text, which a log keeps on one line among others apart by tabs: refuses none, and one with a tab or a line end
	static String oneLine(String name, String text) {
		if (text == null || text.indexOf('\t') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("The " + name + " is a text of one line without tabs.");
		}
		return text;
	}
}
