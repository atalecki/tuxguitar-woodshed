package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.song.models.TGSong;

/**
 * Automatic weights: a session started with the averages of its measures' last scores weighs each measure by the band
 * of its average (90 or more 1x, down to under 45 5x; a measure without scores 1x), unless a flag above 1x is set by
 * hand, which is used instead. The chooser and the weight rule's refusals read the same weights. The song has 8
 * measures of 4/4; the averages are those of the measures given, whatever number of scores is asked.
 */
public class TestAutomaticWeights {

	private final TGSong song = PracticeSongs.song(8);
	private final TGPracticeSettings settings = new TGPracticeSettings();
	private final Map<Integer, Double> averages = new HashMap<Integer, Double>();
	// how many scores the session asked the average of, last
	private int asked;
	private final TGScoreAverages scores = (measure, count) -> {
		this.asked = count;
		Double average = this.averages.get(measure);
		return (average != null ? OptionalDouble.of(average) : OptionalDouble.empty());
	};

	private TestAutomaticWeights set(TGPracticeUnitKind kind, int from, int to, int turns) {
		settings.setUnit(kind);
		settings.setPool(from, to);
		settings.setTurns(turns);
		return this;
	}

	private TestAutomaticWeights average(int measure, double average) {
		this.averages.put(measure, average);
		return this;
	}

	private TGPracticeSession session() throws TGPracticeRefusal {
		return TGPracticeSession.start(settings, song, scores);
	}

	private String weights() throws TGPracticeRefusal {
		return Arrays.toString(session().weights());
	}

	private String start() {
		return PracticeRefusals.outcome(this::session);
	}

	@Test
	public void scoresWeighAndTheLastThreeAreAveragedUntilChanged() {
		assertEquals("true 3", settings.isScoresWeigh() + " " + settings.getScoresAveraged());
	}

	@Test
	public void aMeasureWeighsByTheBandOfItsAverage() throws TGPracticeRefusal {
		average(1, 95).average(2, 89.67).average(3, 74.9).average(5, 59).average(6, 44.9).average(7, 90).average(8, 45);

		assertEquals("[1, 2, 3, 1, 4, 5, 1, 4]", set(TGPracticeUnitKind.MEASURE, 1, 8, 8).weights());
	}

	@Test
	public void aSessionStartedWithoutScoresWeighsByTheFlagsAlone() throws TGPracticeRefusal {
		song.getMeasureHeader(2).setDifficulty(3);
		set(TGPracticeUnitKind.MEASURE, 1, 4, 4);

		assertEquals("[1, 1, 3, 1]", Arrays.toString(TGPracticeSession.start(settings, song).weights()));
	}

	// a flag above 1x is used instead of the scores, lighter or heavier; a flag of 1x is no flag
	@Test
	public void aFlagSetByHandIsUsedInsteadOfTheScores() throws TGPracticeRefusal {
		average(1, 30).average(2, 95).average(3, 30);
		song.getMeasureHeader(0).setDifficulty(2);
		song.getMeasureHeader(1).setDifficulty(4);
		song.getMeasureHeader(2).setDifficulty(1);

		assertEquals("[2, 4, 5, 1, 1, 1, 1, 1]", set(TGPracticeUnitKind.MEASURE, 1, 8, 8).weights());
	}

	@Test
	public void withScoresNotWeighingOnlyTheFlagsCount() throws TGPracticeRefusal {
		average(2, 30);
		song.getMeasureHeader(2).setDifficulty(2);
		settings.setScoresWeigh(false);

		assertEquals("[1, 1, 2, 1, 1, 1, 1, 1]", set(TGPracticeUnitKind.MEASURE, 1, 8, 8).weights());
	}

	@Test
	public void theSessionAsksForTheScoresAveragedAsSet() throws TGPracticeRefusal {
		settings.setScoresAveraged(7);

		set(TGPracticeUnitKind.MEASURE, 1, 8, 8).session();

		assertEquals(7, this.asked);
	}

	// the weights are as the history stands when the session starts
	@Test
	public void theScoresAreReadWhenTheSessionStarts() throws TGPracticeRefusal {
		average(2, 30);
		TGPracticeSession session = set(TGPracticeUnitKind.MEASURE, 1, 8, 8).session();

		average(2, 95).average(3, 30);

		assertEquals("[1, 5, 1, 1, 1, 1, 1, 1]", Arrays.toString(session.weights()));
	}

	// a flag set during the session is read as ever, over the scores; taking it back gives the scores' weight again
	@Test
	public void aFlagSetDuringTheSessionCountsOverTheScores() throws TGPracticeRefusal {
		average(2, 50);
		TGPracticeSession session = set(TGPracticeUnitKind.MEASURE, 1, 8, 8).session();
		song.getMeasureHeader(1).setDifficulty(2);
		String flagged = Arrays.toString(session.weights());
		song.getMeasureHeader(1).setDifficulty(1);

		assertEquals("[1, 2, 1, 1, 1, 1, 1, 1] [1, 4, 1, 1, 1, 1, 1, 1]", flagged + " " + Arrays.toString(session.weights()));
	}

	// what a flag would weigh, asked before it is set: the flag above 1x, the scores' weight for a flag of 1x
	@Test
	public void aFlagAskedAboutIsReadOverTheScores() throws TGPracticeRefusal {
		average(2, 50).average(3, 70);
		TGPracticeSession session = set(TGPracticeUnitKind.MEASURE, 1, 4, 4).session();

		assertEquals("[1, 2, 3, 1] [1, 4, 3, 1] [1, 4, 5, 1]", Arrays.toString(session.weights(2, 2)) + " " + Arrays.toString(session.weights(2, 1)) + " "
			+ Arrays.toString(session.weights(3, 5)));
	}

	@Test
	public void aUnitWeighsAsItsWeakestMeasure() throws TGPracticeRefusal {
		average(5, 80).average(6, 50).average(7, 95);
		settings.setNoConsecutiveRepeats(false);

		assertEquals("[1, 4]", set(TGPracticeUnitKind.LINE, 1, 2, 2).weights());
	}

	// the weight rule counts a weight from scores as it counts a flag
	@Test
	public void theWeightRuleRefusesAutomaticWeightsItCannotPlay() {
		average(1, 70);

		assertEquals("accepted | Measure 1 comes up 3 times in a cycle of 5 turns and would come twice in a row.",
			set(TGPracticeUnitKind.MEASURE, 1, 3, 5).start() + " | " + set(TGPracticeUnitKind.MEASURE, 1, 3, 6).start());
	}

	@Test
	public void fromOneToTenScoresCanBeAveraged() {
		set(TGPracticeUnitKind.MEASURE, 1, 4, 4);
		StringBuilder outcomes = new StringBuilder();
		for (int averaged : new int[] {0, 1, 10, 11}) {
			settings.setScoresAveraged(averaged);
			outcomes.append(averaged).append(": ").append(start()).append(" | ");
		}

		assertEquals("0: Between 1 and 10 scores are averaged. | 1: accepted | 10: accepted | 11: Between 1 and 10 scores are averaged. | ", outcomes.toString());
	}

	// as the interval clock's values are checked only with the clock on
	@Test
	public void theScoresAveragedAreNotCheckedWhileScoresDoNotWeigh() {
		settings.setScoresWeigh(false);
		settings.setScoresAveraged(0);

		assertEquals("accepted", set(TGPracticeUnitKind.MEASURE, 1, 4, 4).start());
	}

	// the chooser draws by the same weights: in a cycle a measure of 3x comes up three times
	@Test
	public void theChooserCountsAutomaticWeights() throws TGPracticeRefusal {
		average(2, 70);
		TGPracticeChooser chooser = set(TGPracticeUnitKind.MEASURE, 1, 4, 6).session().chooser(1);
		int[] times = new int[4];
		for (int turn = 0; turn < 6; turn++) {
			times[chooser.next().getFrom().getNumber() - 1]++;
		}

		assertEquals("[1, 3, 1, 1]", Arrays.toString(times));
	}
}
