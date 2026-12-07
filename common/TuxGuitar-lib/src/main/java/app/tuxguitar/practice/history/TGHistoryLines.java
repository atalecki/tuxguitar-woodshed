package app.tuxguitar.practice.history;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The entries of a practice history as lines of text, one per entry, its parts apart by tabs: a scored measure
 * "S, when, measure, tab track, score, tempo percent, tab digest, preset", a practised measure "P, day, measure, tempo
 * percent, milliseconds". Lines are parsed once, here: one that is no entry (damaged, or of a kind a later version
 * writes) is left out.
 */
final class TGHistoryLines {

	private static final String SEPARATOR = "\t";
	private static final String SCORED = "S";
	private static final String PRACTISED = "P";
	private static final int SCORED_PARTS = 8;
	private static final int PRACTISED_PARTS = 5;

	private TGHistoryLines() {
	}

	// the entries' lines, the scored measures first
	static List<String> write(TGPracticeHistory entries) {
		List<String> lines = new ArrayList<String>();
		entries.getScored().forEach(scored -> lines.add(String.join(SEPARATOR, SCORED, String.valueOf(scored.getWhen()), String.valueOf(scored.getMeasure()),
			String.valueOf(scored.getTabTrack()), String.valueOf(scored.getScore()), String.valueOf(scored.getTempoPercent()), scored.getTabDigest(), scored.getPreset())));
		entries.getPractised().forEach(practised -> lines.add(String.join(SEPARATOR, PRACTISED, practised.getDate().toString(), String.valueOf(practised.getMeasure()),
			String.valueOf(practised.getTempoPercent()), String.valueOf(practised.getMillis()))));
		return lines;
	}

	// the history of the lines that are entries
	static TGPracticeHistory read(List<String> lines) {
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
		List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>();
		for (String line : lines) {
			String[] parts = line.split(SEPARATOR, -1);
			try {
				if (isEntry(parts, SCORED, SCORED_PARTS)) {
					scored.add(TGScoredMeasure.of(Integer.parseInt(parts[2]), Long.parseLong(parts[1]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5]),
						Integer.parseInt(parts[3]), parts[6], parts[7]));
				} else if (isEntry(parts, PRACTISED, PRACTISED_PARTS)) {
					practised.add(TGPractisedMeasure.of(Integer.parseInt(parts[2]), LocalDate.parse(parts[1]), Integer.parseInt(parts[3]), Long.parseLong(parts[4])));
				}
			} catch (IllegalArgumentException | DateTimeException damaged) {
				// no entry: a part is no number or day, or a value no entry has
				continue;
			}
		}
		return TGPracticeHistory.of(scored, practised);
	}

	private static boolean isEntry(String[] parts, String kind, int count) {
		return (parts.length == count && kind.equals(parts[0]));
	}
}
