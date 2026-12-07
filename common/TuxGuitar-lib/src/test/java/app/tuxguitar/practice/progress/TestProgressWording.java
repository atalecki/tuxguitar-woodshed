package app.tuxguitar.practice.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.PracticeSongs;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPractisedMeasure;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.song.models.TGSong;

/**
 * The words Progress shows (TGProgressWording), as the keys and arguments it asks the app's messages for: a message
 * reads here as its key after "transport.progress." and its arguments. The song has 8 measures, a marker "Lick" on 5.
 */
public class TestProgressWording {

	private static final String DAY = "2026-03-01";

	private final TGSong song = PracticeSongs.song(8);
	private final List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
	private final List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>();

	private void score(int measure, int score) {
		long noon = LocalDate.parse(DAY).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
		this.scored.add(TGScoredMeasure.of(measure, noon + this.scored.size(), score, 100, 1, TGTabDigest.of(this.song).of(1, measure), "Normal"));
	}

	private void practise(int measure, int tempoPercent, long millis) {
		this.practised.add(TGPractisedMeasure.of(measure, LocalDate.parse(DAY), tempoPercent, millis));
	}

	private TGProgress progress() {
		PracticeSongs.marker(this.song, 5, "Lick");
		return TGProgress.of(this.song, TGPracticeHistory.of(this.scored, this.practised), 3, ZoneOffset.UTC);
	}

	private static String selection(TGProgressSelection selection) {
		return TGProgressWording.selection(selection, ProgressTexts.MESSAGES);
	}

	@Test
	public void whatIsSelectedIsNamed() {
		TGProgress progress = this.progress();
		assertEquals("selection.song | Lick | selection.measure(12)", selection(progress.song()) + " | " + selection(progress.section("Lick").get()) + " | "
			+ selection(TGProgressSelection.measure(12)));
	}

	private static String time(long millis) {
		return TGProgressWording.time(millis, ProgressTexts.MESSAGES);
	}

	// minutes to a tenth under an hour; hours and minutes from an hour on, the minutes in two digits
	@Test
	public void aTimeIsInMinutesOrFromAnHourOnInHoursAndMinutes() {
		assertEquals("time.minutes(0.0) | time.minutes(12.5) | time.minutes(60.0)", time(0) + " | " + time(750000) + " | " + time(3599999));
		assertEquals("time.hours(1, 00) | time.hours(1, 05) | time.hours(1, 06) | time.hours(12, 30)", time(3600000) + " | " + time(3900000 + 29999) + " | "
			+ time(3900000 + 30000) + " | " + time(45000000));
	}

	private String summary(TGProgressSelection selection) {
		TGProgress progress = this.progress();
		return TGProgressWording.summary(selection, progress.trend(selection), ProgressTexts.MESSAGES);
	}

	// the selection, the time practised, the best tempo, the latest score rounded halves up
	@Test
	public void theSummaryNamesTheSelectionAndSumsUpItsTrend() {
		this.score(2, 81);
		this.score(2, 82);
		this.practise(2, 90, 750000);
		assertEquals("summary(selection.measure(2), time.minutes(12.5), tempo(90), 82)", this.summary(TGProgressSelection.measure(2)));
	}

	@Test
	public void theSummarySaysADashForWhatItHasNot() {
		this.score(2, 81);
		this.practise(3, 90, 750000);
		assertEquals("summary(selection.measure(2), time.minutes(0.0), -, 81) | summary(selection.measure(3), time.minutes(12.5), tempo(90), -)",
			this.summary(TGProgressSelection.measure(2)) + " | " + this.summary(TGProgressSelection.measure(3)));
	}

	@Test
	public void theSummaryOfNothingYetSaysSo() {
		assertEquals("summary.empty(selection.song)", this.summary(TGProgressSelection.song(8)));
	}

	@Test
	public void aMeasureOfTheMapSaysItsAverageAndBandOrThatItWasNeverScored() {
		this.score(2, 54);
		this.score(2, 55);
		List<TGProgressMap.Cell> cells = this.progress().getMap().getGroups().get(0).getCells();
		assertEquals("map.never(1) | map.scored(2, 55, 4)", TGProgressWording.cell(cells.get(0), ProgressTexts.MESSAGES) + " | " + TGProgressWording.cell(cells.get(1), ProgressTexts.MESSAGES));
	}

	private String day(int measure) {
		return TGProgressWording.day(this.progress().trend(TGProgressSelection.measure(measure)).getDays().get(0), ProgressTexts.MESSAGES);
	}

	@Test
	public void aDayOfTheChartSaysItsDateScoreTopTempoAndMinutes() {
		this.score(2, 81);
		this.score(2, 82);
		this.practise(2, 90, 750000);
		this.practise(3, 60, 3000);
		this.score(4, 70);
		assertEquals("chart.day(2026-03-01, 82, tempo(90), 12.5) | chart.day(2026-03-01, -, tempo(60), 0.1) | chart.day(2026-03-01, 70, -, 0.0)",
			this.day(2) + " | " + this.day(3) + " | " + this.day(4));
	}

	@Test
	public void theLegendsHaveTheirTexts() {
		assertEquals("legend.1 legend.5 legend.0 chart.tempo chart.empty", TGProgressWording.band(1, ProgressTexts.MESSAGES) + " " + TGProgressWording.band(5, ProgressTexts.MESSAGES)
			+ " " + TGProgressWording.band(TGProgressMap.NEVER, ProgressTexts.MESSAGES) + " " + TGProgressWording.series("tempo", ProgressTexts.MESSAGES) + " "
			+ TGProgressWording.nothingYet(ProgressTexts.MESSAGES));
	}
}
