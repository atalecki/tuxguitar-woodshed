package app.tuxguitar.practice.progress;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import app.tuxguitar.practice.TGPracticeWording.Messages;
import app.tuxguitar.practice.history.TGPracticeDay;

/**
 * The words Progress shows, looked up in the app's messages (keys and their arguments) so that it words them in its
 * own language: what is selected ("Whole song", a section's title, "Measure 12"), the line that sums up its trend
 * ("Measure 12: 12.5 min practised, best tempo 90%, latest score 82"), a time practised ("12.5 min", "1 h 05 min"),
 * what a measure of the map says of itself ("Measure 12: average 54, 4x"), what a day of the chart says ("2026-03-01:
 * score 82, top tempo 90%, 12.5 min"), and the legends' texts. A number is rounded, halves up; "-" stands for none.
 */
public final class TGProgressWording {

	private static final String KEY = "transport.progress.";
	private static final String NONE = "-";
	private static final long MINUTE = 60000L;
	private static final long HOUR = 60 * MINUTE;

	private TGProgressWording() {
	}

	private static String get(Messages messages, String key, Object... arguments) {
		String[] texts = new String[arguments.length];
		for (int index = 0; index < arguments.length; index++) {
			texts[index] = String.valueOf(arguments[index]);
		}
		return messages.get(KEY + key, texts);
	}

	// "Whole song", a section's title, "Measure 12"
	public static String selection(TGProgressSelection selection, Messages messages) {
		if (selection.getKind() == TGProgressSelection.Kind.SECTION) {
			return selection.getTitle();
		}
		return (selection.getKind() == TGProgressSelection.Kind.SONG ? get(messages, "selection.song") : get(messages, "selection.measure", selection.getFirst()));
	}

	// "12.5 min" under an hour (to a tenth), "1 h 05 min" from an hour on (to the minute, halves up)
	public static String time(long millis, Messages messages) {
		if (millis < HOUR) {
			return get(messages, "time.minutes", String.format(Locale.ROOT, "%.1f", millis / (double) MINUTE));
		}
		long minutes = Math.round(millis / (double) MINUTE);
		return get(messages, "time.hours", minutes / 60, String.format(Locale.ROOT, "%02d", minutes % 60));
	}

	// a score rounded, halves up: "82"
	static String score(double score) {
		return String.valueOf(Math.round(score));
	}

	private static String score(OptionalDouble score) {
		return (score.isPresent() ? score(score.getAsDouble()) : NONE);
	}

	// a tempo in percent of the written tempo: "90%"
	static String tempo(int tempo, Messages messages) {
		return get(messages, "tempo", tempo);
	}

	private static String tempo(OptionalInt tempo, Messages messages) {
		return (tempo.isPresent() ? tempo(tempo.getAsInt(), messages) : NONE);
	}

	// what sums up the trend of the selection; of a trend without a day, that there is nothing yet
	public static String summary(TGProgressSelection selection, TGProgressTrend trend, Messages messages) {
		if (trend.isEmpty()) {
			return get(messages, "summary.empty", selection(selection, messages));
		}
		return get(messages, "summary", selection(selection, messages), time(trend.getMillis(), messages), tempo(trend.getBestTempo(), messages), score(trend.getLatestScore()));
	}

	// what a measure of the map says of itself: its average and band, or that it was never scored
	public static String cell(TGProgressMap.Cell cell, Messages messages) {
		if (cell.getBand() == TGProgressMap.NEVER) {
			return get(messages, "map.never", cell.getMeasure());
		}
		return get(messages, "map.scored", cell.getMeasure(), score(cell.getAverage()), cell.getBand());
	}

	// what a day of the chart says: its date, score, top tempo and minutes (to a tenth)
	public static String day(TGPracticeDay day, Messages messages) {
		return get(messages, "chart.day", day.getDate(), score(day.getScore()), tempo(day.getTempoPercent(), messages), String.format(Locale.ROOT, "%.1f", day.getMillis() / (double) MINUTE));
	}

	// the legend's text of a band (1 to 5: "1x: 90 or more"), or of a measure never scored (TGProgressMap.NEVER)
	static String band(int band, Messages messages) {
		return get(messages, "legend." + band);
	}

	// the legend's text of a series of the trend: "score", "tempo", "minutes"
	static String series(String series, Messages messages) {
		return get(messages, "chart." + series);
	}

	// what the chart says when there is no day
	static String nothingYet(Messages messages) {
		return get(messages, "chart.empty");
	}
}
