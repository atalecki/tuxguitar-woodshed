package app.tuxguitar.practice.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.PracticeSongs;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPractisedMeasure;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.song.models.TGSong;

/**
 * Progress, the practice history as it is read (TGProgress): the song map, every measure by the average of its last
 * scores that count and its band, grouped under the markers; what can be selected of it (the song, a marker's section,
 * a measure) and the trend and summary of a selection. The song has 8 measures; scores are kept against track 1's tab
 * as it is, the oldest first, a second apart from noon (UTC) of the day.
 */
public class TestProgress {

	private static final String DAY = "2026-03-01";

	private final TGSong song = PracticeSongs.song(8);
	private final List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
	private final List<TGPractisedMeasure> practised = new ArrayList<TGPractisedMeasure>();

	private void score(String day, int measure, String tab, int... scores) {
		long noon = LocalDate.parse(day).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
		for (int i = 0; i < scores.length; i++) {
			this.scored.add(TGScoredMeasure.of(measure, noon + (this.scored.size() + 1) * 1000L, scores[i], 100, 1, tab, "Normal"));
		}
	}

	// scored on the day against the tab as it is now
	private void score(String day, int measure, int... scores) {
		this.score(day, measure, TGTabDigest.of(this.song).of(1, measure), scores);
	}

	private void practise(String day, int measure, int tempoPercent, long millis) {
		this.practised.add(TGPractisedMeasure.of(measure, LocalDate.parse(day), tempoPercent, millis));
	}

	private TGProgress progress(int scoresAveraged) {
		return TGProgress.of(this.song, TGPracticeHistory.of(this.scored, this.practised), scoresAveraged, ZoneOffset.UTC);
	}

	private TGProgress progress() {
		return this.progress(3);
	}

	private static String read(TGProgressTrend trend) {
		return trend.getDays().stream().map(String::valueOf).collect(Collectors.joining(" | "));
	}

	// the average of the last 3 scores, rounded halves up, and its band: 20 is too old to count
	@Test
	public void theMapShowsEachMeasuresAverageAndBandAndTheMeasuresNeverScored() {
		this.score(DAY, 1, 95, 96, 97);
		this.score(DAY, 2, 20, 50, 55, 58);
		assertEquals("96 1x, 54 4x, -, -, -, -, -, -", this.progress().getMap().toString());
	}

	// 89.5 reads 90 but is under 90: band 2, as the weight has it
	@Test
	public void anAverageIsRoundedForReadingOnlyItsBandIsOfTheAverageItself() {
		this.score(DAY, 3, 89, 90);
		TGProgressMap.Cell cell = this.progress().getMap().getGroups().get(0).getCells().get(2);
		assertEquals("3 OptionalDouble[89.5] 2 90 2x", cell.getMeasure() + " " + cell.getAverage() + " " + cell.getBand() + " " + cell);
	}

	@Test
	public void aMeasureNeverScoredHasNoAverageAndBandNone() {
		TGProgressMap.Cell cell = this.progress().getMap().getGroups().get(0).getCells().get(7);
		assertEquals("8 OptionalDouble.empty 0 -", cell.getMeasure() + " " + cell.getAverage() + " " + cell.getBand() + " " + cell);
		assertEquals(0, TGProgressMap.NEVER);
	}

	@Test
	public void theMapFollowsTheScoresAveraged() {
		this.score(DAY, 2, 20, 50, 55, 90);
		assertEquals("-, 90 1x, -, -, -, -, -, - / -, 54 4x, -, -, -, -, -, -", this.progress(1).getMap() + " / " + this.progress(10).getMap());
	}

	@Test
	public void theMapLeavesOutAScoreWhoseTabHasChangedSince() {
		this.score(DAY, 2, "another tab", 50, 55, 58);
		this.score(DAY, 3, 70);
		assertEquals("-, -, 70 3x, -, -, -, -, -", this.progress().getMap().toString());
	}

	// a song without a marker is one group without a title, of all its measures
	@Test
	public void aSongWithoutAMarkerIsOneGroup() {
		List<TGProgressMap.Group> groups = this.progress().getMap().getGroups();
		assertEquals("1 null 1-8 8", groups.size() + " " + groups.get(0).getTitle() + " " + groups.get(0).getFirst() + "-" + groups.get(0).getLast() + " "
			+ groups.get(0).getCells().size());
		assertEquals(8, this.progress().getMap().countMeasures());
	}

	// the measures before the first marker first, without a title
	@Test
	public void theMapGroupsTheMeasuresUnderTheirMarkers() {
		PracticeSongs.marker(this.song, 3, "Intro");
		PracticeSongs.marker(this.song, 5, "Lick");
		this.score(DAY, 4, 80);
		assertEquals("-, - | Intro: -, 80 2x | Lick: -, -, -, -", this.progress().getMap().toString());
		assertEquals("null 1-2, Intro 3-4, Lick 5-8", this.progress().getMap().getGroups().stream()
			.map(group -> group.getTitle() + " " + group.getFirst() + "-" + group.getLast()).collect(Collectors.joining(", ")));
	}

	@Test
	public void aMarkerOnTheFirstMeasureLeavesNoGroupWithoutATitle() {
		PracticeSongs.marker(this.song, 1, "Intro");
		PracticeSongs.marker(this.song, 5, "");
		assertEquals("Intro: -, -, -, - | #5: -, -, -, -", this.progress().getMap().toString());
	}

	@Test
	public void oneMeasureBeforeTheFirstMarkerIsAGroupOfItsOwn() {
		PracticeSongs.marker(this.song, 2, "Lick");
		assertEquals("- | Lick: -, -, -, -, -, -, -", this.progress().getMap().toString());
	}

	// what can be selected: the song, a group with a title, a measure
	@Test
	public void theSongASectionAndAMeasureCanBeSelected() {
		PracticeSongs.marker(this.song, 5, "Lick");
		TGProgress progress = this.progress();
		assertEquals("SONG 1-8 null | SECTION 5-8 Lick | MEASURE 3-3 null", read(progress.song()) + " | " + read(progress.section("Lick").get()) + " | "
			+ read(TGProgressSelection.measure(3)));
		assertEquals("SONG 1-8 | SECTION Lick 5-8 | MEASURE 3-3", progress.song() + " | " + progress.section("Lick").get() + " | " + TGProgressSelection.measure(3));
		assertEquals("false false", progress.section("Solo").isPresent() + " " + progress.getMap().getGroups().get(0).getSelection().isPresent());
		assertEquals(progress.section("Lick"), progress.getMap().getGroups().get(1).getSelection());
	}

	private static String read(TGProgressSelection selection) {
		return selection.getKind() + " " + selection.getFirst() + "-" + selection.getLast() + " " + selection.getTitle();
	}

	@Test
	public void selectionsAreTheSameWhenTheySelectTheSame() {
		assertEquals(TGProgressSelection.measure(3), TGProgressSelection.measure(3));
		assertEquals(TGProgressSelection.measure(3).hashCode(), TGProgressSelection.measure(3).hashCode());
		assertEquals("false false false false false", TGProgressSelection.measure(3).equals(TGProgressSelection.measure(4)) + " "
			+ TGProgressSelection.measure(3).equals(TGProgressSelection.section("3", 3, 3)) + " " + TGProgressSelection.section("A", 3, 4).equals(TGProgressSelection.section("B", 3, 4))
			+ " " + TGProgressSelection.section("A", 3, 4).equals(TGProgressSelection.section("A", 3, 5)) + " " + TGProgressSelection.measure(3).equals("measure 3"));
		assertEquals("false", String.valueOf(TGProgressSelection.section("A", 3, 4).equals(TGProgressSelection.section("A", 2, 4))));
	}

	// the trend of the song is the whole song's, a section's and a measure's count their measures only
	@Test
	public void theTrendOfASelectionCountsItsMeasuresOnly() {
		PracticeSongs.marker(this.song, 1, "Intro");
		PracticeSongs.marker(this.song, 5, "Lick");
		this.score(DAY, 2, 40);
		this.score(DAY, 5, 80);
		this.practise("2026-03-02", 6, 70, 30000L);
		TGProgress progress = this.progress();
		assertEquals("2026-03-01: score 60.0, tempo -, 0 ms | 2026-03-02: score -, tempo 70, 30000 ms", read(progress.trend(progress.song())));
		assertEquals("2026-03-01: score 80.0, tempo -, 0 ms | 2026-03-02: score -, tempo 70, 30000 ms", read(progress.trend(progress.section("Lick").get())));
		assertEquals("2026-03-01: score 40.0, tempo -, 0 ms", read(progress.trend(TGProgressSelection.measure(2))));
		assertEquals("", read(progress.trend(TGProgressSelection.measure(3))));
	}

	// a score whose tab has changed stays in the trend: it is what was played then
	@Test
	public void aScoreWhoseTabHasChangedStaysInTheTrend() {
		this.score(DAY, 2, "another tab", 50);
		assertEquals("2026-03-01: score 50.0, tempo -, 0 ms", read(this.progress().trend(this.progress().song())));
	}

	private static String summary(TGProgressTrend trend) {
		return trend.getMillis() + " ms, best " + trend.getBestTempo() + ", latest " + trend.getLatestScore();
	}

	// the time of all its days, the top tempo of any day, the score of the last day that has one
	@Test
	public void aTrendSumsUpItsDays() {
		this.score("2026-03-01", 2, 40, 61);
		this.score("2026-03-02", 2, 70);
		this.practise("2026-03-01", 2, 80, 60000L);
		this.practise("2026-03-02", 2, 110, 1000L);
		this.practise("2026-03-03", 2, 90, 30000L);
		assertEquals("91000 ms, best OptionalInt[110], latest OptionalDouble[70.0]", summary(this.progress().trend(this.progress().song())));
	}

	@Test
	public void aTrendOfNoDaySumsUpToNothing() {
		TGProgressTrend trend = this.progress().trend(this.progress().song());
		assertEquals("true 0 ms, best OptionalInt.empty, latest OptionalDouble.empty", trend.isEmpty() + " " + summary(trend));
		this.practise(DAY, 2, 80, 60000L);
		assertEquals("false 60000 ms, best OptionalInt[80], latest OptionalDouble.empty", this.progress().trend(this.progress().song()).isEmpty() + " "
			+ summary(this.progress().trend(this.progress().song())));
	}

	// a selection the song still has is kept as the song changes; one it has no more gives way to the song
	@Test
	public void aSelectionIsKeptWhileTheSongHasIt() {
		PracticeSongs.marker(this.song, 5, "Lick");
		TGProgress progress = this.progress();
		TGProgressSelection lick = progress.section("Lick").get();
		assertEquals(lick, progress.keep(lick));
		assertEquals(TGProgressSelection.measure(8), progress.keep(TGProgressSelection.measure(8)));
		assertEquals(progress.song(), progress.keep(TGProgressSelection.measure(9)));
		assertEquals(progress.song(), progress.keep(TGProgressSelection.section("Lick", 5, 7)));
		assertEquals(progress.song(), progress.keep(TGProgressSelection.section("Solo", 5, 8)));
		assertEquals(progress.song(), progress.keep(TGProgressSelection.song(4)));
		assertEquals(progress.song(), progress.keep(null));
	}
}
