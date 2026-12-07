package app.tuxguitar.practice.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.history.TGPracticeDay;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPractisedMeasure;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.progress.TGProgressMark.Kind;
import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * How the trend chart looks (TGProgressChartLook), as the marks an app paints, and which day lies where. The chart is
 * 412 wide and 330 high: its panels go across from 40 to 368, the days from 54 to 354; the legend's row is at 17; the
 * percent panel goes from 28 down to its baseline at 228, the minutes' from 244 down to 304; the dates are at 314.
 * Texts are 7 wide per character. All of measure 1.
 */
public class TestProgressChartLook {

	private final List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
	private final List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>();

	private void score(String day, int score) {
		long noon = LocalDate.parse(day).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
		this.scored.add(TGScoredMeasure.of(1, noon + this.scored.size(), score, 100, 1, "tab", "Normal"));
	}

	private void practise(String day, int tempoPercent, double minutes) {
		this.practised.add(TGPractisedMeasure.of(1, LocalDate.parse(day), tempoPercent, (long) (minutes * 60000)));
	}

	private TGProgressTrend trend() {
		return new TGProgressTrend(TGPracticeHistory.of(this.scored, this.practised).days(1, 1, ZoneOffset.UTC));
	}

	private TGProgressChartLook look(float width) {
		return TGProgressChartLook.of(this.trend(), width, 330, ProgressTexts.MESSAGES, ProgressTexts.WIDTH);
	}

	private TGProgressChartLook look() {
		return this.look(412);
	}

	private static String read(List<TGProgressMark> marks, Predicate<TGProgressMark> which) {
		return marks.stream().filter(which).map(String::valueOf).collect(Collectors.joining(" | "));
	}

	private String marks(Predicate<TGProgressMark> which) {
		return read(this.look().getMarks(), which);
	}

	private static Predicate<TGProgressMark> of(Kind kind, Role role) {
		return mark -> mark.getKind() == kind && mark.getRole() == role;
	}

	// the data's marks: lines, dots and bars, without the legend's keys (above the panels)
	private static Predicate<TGProgressMark> drawn(Role role) {
		return mark -> mark.getRole() == role && mark.getKind() != Kind.TEXT && mark.getY() >= 28;
	}

	@Test
	public void aTrendWithoutADayIsOneLineSayingNothingYet() {
		assertEquals("TEXT MUTED 'chart.empty' 206,165 MIDDLE", this.marks(mark -> true));
		assertEquals(false, this.look().dayAt(206).isPresent());
	}

	// a key and a name per series from the panels' left: a line with a dot for each line, a square for the bars
	@Test
	public void theLegendNamesTheThreeSeries() {
		this.score("2026-03-01", 50);
		assertEquals("PATH SCORE 40,17 58,17 | DOT SCORE 49,17 8 | TEXT MUTED 'chart.score' 62,17 START | "
			+ "PATH TEMPO 153,17 171,17 | DOT TEMPO 162,17 8 | TEXT MUTED 'chart.tempo' 175,17 START | "
			+ "FILL MINUTES 270,12 10x10 | TEXT MUTED 'chart.minutes' 288,17 START", read(this.look().getMarks().subList(0, 8), mark -> true));
	}

	// the percent axis: its baseline and a grid line every 25 up to 100, each with its number before it
	@Test
	public void thePercentAxisGoesFromNoughtToAHundred() {
		this.score("2026-03-01", 50);
		assertEquals("FILL AXIS 40,228 328x1 | FILL AXIS 40,304 328x1", this.marks(of(Kind.FILL, Role.AXIS)));
		assertEquals("FILL GRID 40,178 328x1 | FILL GRID 40,128 328x1 | FILL GRID 40,78 328x1 | FILL GRID 40,28 328x1 | FILL GRID 40,244 328x1", this.marks(of(Kind.FILL, Role.GRID)));
		assertEquals("TEXT MUTED '0' 34,228 END | TEXT MUTED '25' 34,178 END | TEXT MUTED '50' 34,128 END | TEXT MUTED '75' 34,78 END | TEXT MUTED '100' 34,28 END | "
			+ "TEXT MUTED '1' 34,244 END | TEXT MUTED '0' 34,304 END", this.marks(mark -> mark.getAlign() == TGProgressMark.Align.END));
	}

	// a tempo above 100% makes the axis end at the next step at or above it: every 25 up to 150, 50 up to 300, 100 above
	@Test
	public void aTempoAboveAHundredPercentMakesThePercentAxisLonger() {
		assertEquals("100 100 125 125 150 200 200 300 400 400 500", percentTop(0) + " " + percentTop(100) + " " + percentTop(101) + " " + percentTop(125) + " "
			+ percentTop(126) + " " + percentTop(151) + " " + percentTop(200) + " " + percentTop(300) + " " + percentTop(301) + " " + percentTop(400) + " " + percentTop(401));
		assertEquals("25 25 50 50 100", TGProgressChartLook.percentStep(100) + " " + TGProgressChartLook.percentStep(150) + " " + TGProgressChartLook.percentStep(151) + " "
			+ TGProgressChartLook.percentStep(300) + " " + TGProgressChartLook.percentStep(301));
		this.practise("2026-03-01", 180, 1);
		assertEquals("TEXT MUTED '0' 34,228 END | TEXT MUTED '50' 34,178 END | TEXT MUTED '100' 34,128 END | TEXT MUTED '150' 34,78 END | TEXT MUTED '200' 34,28 END",
			this.marks(mark -> mark.getAlign() == TGProgressMark.Align.END && mark.getY() <= 228));
		assertEquals("DOT TEMPO 204,48 8", this.marks(drawn(Role.TEMPO)));
	}

	// the top of the percent axis for a day practised at that tempo (0: a day only scored)
	private static int percentTop(int tempo) {
		List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>();
		if (tempo > 0) {
			practised.add(TGPractisedMeasure.of(1, LocalDate.parse("2026-03-01"), tempo, 1000));
		}
		List<TGScoredMeasure> scored = List.of(TGScoredMeasure.of(1, 0, 50, 100, 1, "tab", "Normal"));
		return TGProgressChartLook.percentTop(TGPracticeHistory.of(scored, practised).days(1, 1, ZoneOffset.UTC));
	}

	// one day lies in the middle: a dot in a ring of the background for each value it has, no line; a bar for its minutes
	@Test
	public void aSingleDayIsAPointNotALine() {
		this.score("2026-03-01", 50);
		this.practise("2026-03-01", 80, 0.5);
		assertEquals("DOT SURFACE 204,128 12 | DOT SCORE 204,128 8 | DOT SURFACE 204,68 12 | DOT TEMPO 204,68 8 | FILL MINUTES 192,274 24x30",
			this.marks(drawn(Role.SCORE).or(drawn(Role.TEMPO)).or(drawn(Role.MINUTES)).or(drawn(Role.SURFACE))));
		assertEquals("TEXT MUTED '2026-03-01' 204,314 MIDDLE", this.marks(mark -> mark.getY() == 314));
	}

	// days lie across by their dates, the first and the last 14 inside the panel: the 2nd of 1st to 4th at a third
	@Test
	public void aLineJoinsTheDaysThatHaveItsValueEachByItsDate() {
		this.score("2026-03-01", 50);
		this.score("2026-03-02", 75);
		this.score("2026-03-04", 100);
		this.practise("2026-03-01", 60, 1);
		this.practise("2026-03-04", 90, 1);
		assertEquals("PATH SCORE 54,128 154,78 354,28", this.marks(of(Kind.PATH, Role.SCORE).and(drawn(Role.SCORE))));
		assertEquals("PATH TEMPO 54,108 354,48", this.marks(of(Kind.PATH, Role.TEMPO).and(drawn(Role.TEMPO))));
		assertEquals("DOT SCORE 54,128 8 | DOT SCORE 154,78 8 | DOT SCORE 354,28 8", this.marks(of(Kind.DOT, Role.SCORE).and(drawn(Role.SCORE))));
		assertEquals(5, this.look().getMarks().stream().filter(of(Kind.DOT, Role.SURFACE)).count());
	}

	// the last value of each line after its end; a score is rounded
	@Test
	public void theLastValueOfEachLineIsWrittenAtItsEnd() {
		this.score("2026-03-01", 50);
		this.score("2026-03-04", 81);
		this.score("2026-03-04", 82);
		this.practise("2026-03-01", 60, 1);
		this.practise("2026-03-02", 40, 1);
		assertEquals("TEXT INK '82' 364,65 START | TEXT INK 'tempo(40)' 164,148 START", this.marks(mark -> mark.getRole() == Role.INK));
	}

	// closer than 14 they would run into each other: neither is written; a line alone has its value written
	@Test
	public void twoLastValuesThatWouldRunIntoEachOtherAreNotWritten() {
		this.score("2026-03-01", 50);
		this.practise("2026-03-01", 56, 1);
		assertEquals("", this.marks(mark -> mark.getRole() == Role.INK));
		assertEquals("true true true false true", TGProgressChartLook.apart(new float[] {1, 100}, new float[] {1, 114}) + " " + TGProgressChartLook.apart(new float[] {1, 114}, new float[] {1, 100})
			+ " " + TGProgressChartLook.apart(new float[0], new float[] {1, 100}) + " " + TGProgressChartLook.apart(new float[] {1, 100}, new float[] {1, 113.9f}) + " "
			+ TGProgressChartLook.apart(new float[] {1, 100}, new float[0]));
	}

	@Test
	public void aLineAloneHasItsLastValueWritten() {
		this.practise("2026-03-01", 56, 1);
		assertEquals("TEXT INK 'tempo(56)' 214,116 START", this.marks(mark -> mark.getRole() == Role.INK));
		this.practised.clear();
		this.score("2026-03-01", 56);
		assertEquals("TEXT INK '56' 214,116 START", this.marks(mark -> mark.getRole() == Role.INK));
	}

	private void scoreDays(int count) {
		for (int day = 0; day < count; day++) {
			this.score(LocalDate.parse("2026-01-01").plusDays(day).toString(), 50);
		}
	}

	// 40 days have their dots, 41 are a line alone
	@Test
	public void aLineOfManyDaysHasNoDots() {
		this.scoreDays(40);
		assertEquals("40 1", this.look().getMarks().stream().filter(of(Kind.DOT, Role.SCORE).and(drawn(Role.SCORE))).count() + " "
			+ this.look().getMarks().stream().filter(of(Kind.PATH, Role.SCORE).and(drawn(Role.SCORE))).count());
		this.scoreDays(41);
		assertEquals("0 1", this.look().getMarks().stream().filter(of(Kind.DOT, Role.SCORE).and(drawn(Role.SCORE))).count() + " "
			+ this.look().getMarks().stream().filter(of(Kind.PATH, Role.SCORE).and(drawn(Role.SCORE))).count());
	}

	// the minutes' axis ends at the first of 1, 2, 5, 10, 20, 50, 100... not under the most minutes of a day
	@Test
	public void theMinutesAxisEndsAtARoundNumberNotUnderTheMostMinutes() {
		assertEquals("1 1 2 2 5 5 10 20 50 100 200", TGProgressChartLook.minutesTop(0) + " " + TGProgressChartLook.minutesTop(1) + " " + TGProgressChartLook.minutesTop(1.01) + " "
			+ TGProgressChartLook.minutesTop(2) + " " + TGProgressChartLook.minutesTop(2.01) + " " + TGProgressChartLook.minutesTop(5) + " " + TGProgressChartLook.minutesTop(5.01) + " "
			+ TGProgressChartLook.minutesTop(10.01) + " " + TGProgressChartLook.minutesTop(20.01) + " " + TGProgressChartLook.minutesTop(50.01) + " " + TGProgressChartLook.minutesTop(100.01));
	}

	// bars from the baseline up, as high as their minutes on an axis to 5; a day not practised on has none; even the
	// shortest time shows, 1 high
	@Test
	public void aDaysMinutesAreABarFromTheBaseline() {
		this.practise("2026-03-01", 100, 5);
		this.practise("2026-03-02", 100, 2.5);
		this.score("2026-03-03", 50);
		this.practise("2026-03-04", 100, 0.001);
		assertEquals("FILL MINUTES 42,244 24x60 | FILL MINUTES 142,274 24x30 | FILL MINUTES 342,303 24x1", this.marks(drawn(Role.MINUTES)));
		assertEquals("TEXT MUTED '5' 34,244 END", this.marks(mark -> mark.getAlign() == TGProgressMark.Align.END && mark.getY() == 244));
	}

	// bars are 24 wide at most, and leave a gap of 2 between the two closest days, down to 2 wide
	@Test
	public void barsAreAsWideAsTheClosestDaysLeaveRoomFor() {
		this.practise("2026-03-01", 100, 1);
		this.practise("2026-03-02", 100, 1);
		this.practise("2026-03-31", 100, 1);
		assertEquals("FILL MINUTES 50,244 8x60 | FILL MINUTES 60,244 8x60 | FILL MINUTES 350,244 8x60", this.marks(drawn(Role.MINUTES)));
		this.practise("2027-03-01", 100, 1);
		assertEquals("2.0 2.0", this.look().getMarks().stream().filter(drawn(Role.MINUTES)).map(mark -> String.valueOf(mark.getWidth())).distinct().collect(Collectors.joining(" "))
			+ " " + TGProgressChartLook.BAR_LEAST);
	}

	private String dates(float width) {
		return this.look(width).getMarks().stream().filter(mark -> mark.getY() == 314).map(mark -> mark.getText().substring(8) + " at " + (int) mark.getX())
			.collect(Collectors.joining(", "));
	}

	// a date is 70 wide: at 78 apart all are written, closer the ones that would run into the one before are left out
	@Test
	public void asManyDatesAreWrittenAsFitSideBySide() {
		this.score("2026-03-01", 50);
		this.score("2026-03-02", 50);
		this.score("2026-03-03", 50);
		this.score("2026-03-04", 50);
		assertEquals("01 at 54, 02 at 132, 03 at 210, 04 at 288", this.dates(84 + 28 + 3 * 78));
		assertEquals("01 at 54, 03 at 209", this.dates(84 + 28 + 3 * 78 - 1.5f));
		assertEquals("01 at 54, 02 at 154, 03 at 254, 04 at 354", this.dates(412));
	}

	private String dayAt(float x) {
		return this.look().dayAt(x).map(day -> day.getDate().toString()).orElse("none");
	}

	// between the panels' sides the nearest day, the earlier of two as near; none outside
	@Test
	public void aPointAcrossIsTheNearestDay() {
		this.score("2026-03-01", 50);
		this.score("2026-03-02", 75);
		this.score("2026-03-04", 100);
		assertEquals("2026-03-01 2026-03-01 2026-03-02 2026-03-02 2026-03-04 2026-03-04", this.dayAt(40) + " " + this.dayAt(104) + " " + this.dayAt(104.1f) + " " + this.dayAt(254) + " "
			+ this.dayAt(254.1f) + " " + this.dayAt(368));
		assertEquals("none none", this.dayAt(39.9f) + " " + this.dayAt(368.1f));
	}

	@Test
	public void theMarksCannotBeChangedByWhatReadsThem() {
		assertThrows(UnsupportedOperationException.class, () -> this.look().getMarks().clear());
	}

	@Test
	public void aDayIsTheTrendsOwn() {
		this.score("2026-03-01", 50);
		TGPracticeDay day = this.look().dayAt(100).get();
		assertEquals("2026-03-01: score 50.0, tempo -, 0 ms", day.toString());
	}
}
