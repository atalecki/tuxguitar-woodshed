package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGTempo;

/**
 * A step's tempo is an exact fraction of the written one: p% plays the song at p/100 of it, b bpm at b over the written
 * bpm it is read against. A quarter note then lasts the written microseconds over that fraction, rounded down as the
 * player's sequence rounds the Percentage of Tempo, and is heard as so many bpm, rounded to the nearest. Unrounded, the
 * audio's sample time hears it, and the session's schedule reckons so many ticks of it, rounded down at the end.
 */
public class TestTempoScale {

	private static TGTempo tempo(int bpm) {
		TGTempo tempo = new TGFactory().newTempo();
		tempo.setQuarterValue(bpm);
		return tempo;
	}

	// the sequence's own formula for a quarter note at the Percentage of Tempo (MidiSequenceParser.usq, before it read a
	// scale)
	private static int sequenceUsq(TGTempo tempo, int percent) {
		return (int) (tempo.getInUSQ() * 100.00 / percent);
	}

	// whether a percent scale reads a value (a written bpm, a span in ms) as the formula it replaced did
	private interface Same {
		boolean test(int value, int percent);
	}

	// for how many values (first to last) and percents (1 to 1000) a percent scale reads otherwise than the formula it
	// replaced did
	private static long differ(int first, int last, Same same) {
		return IntStream.rangeClosed(first, last).mapToLong(value -> IntStream.rangeClosed(1, 1000).filter(percent -> !same.test(value, percent)).count()).sum();
	}

	// for how many written tempos (1 to 400 bpm) and percents a percent scale reads otherwise than the Percentage of Tempo
	// did
	private static long differ(Same same) {
		return differ(1, 400, same);
	}

	@Test
	public void aPercentLastsAsLongAsThePercentageOfTempoDoesForEveryPercentAndTempo() {
		assertEquals(0, differ((bpm, percent) -> TGTempoScale.percent(percent).usq(tempo(bpm)) == sequenceUsq(tempo(bpm), percent)));
	}

	// the audio's formula (TGSampleTime.tempo, before it read a scale)
	@Test
	public void aPercentIsHeardAtTheTempoTimesThePercentageForEveryPercentAndTempo() {
		assertEquals(0, differ((bpm, percent) -> TGTempoScale.percent(percent).exactBpm(bpm) == bpm * percent / 100.0));
	}

	// the schedule's formula (TGPracticeSchedule.micros, before it read a scale), for a 4/4 measure and an odd few ticks
	@Test
	public void aPercentLastsAsLongAsTheScheduleReckonedForEveryPercentAndTempo() {
		assertEquals(0, differ((bpm, percent) -> scheduled(3840, tempo(bpm), percent) && scheduled(7, tempo(bpm), percent)));
	}

	private static boolean scheduled(long ticks, TGTempo tempo, int percent) {
		return TGTempoScale.percent(percent).micros(ticks, tempo) == ticks * 60000000L * 100 / (960L * tempo.getQuarterValue() * percent);
	}

	// 120 at 65% is 78 exactly; 97 at 65% is 63.05; 120 at 90 bpm is 90; 100 at 2/3 is 66.67, not rounded
	@Test
	public void aTempoIsHeardExactlyBeforeRounding() {
		assertEquals("78.0 63.05 90.0 66.66666666666667", TGTempoScale.percent(65).exactBpm(120) + " " + TGTempoScale.percent(65).exactBpm(97) + " "
			+ TGTempoScale.bpm(90, 120).exactBpm(120) + " " + TGTempoScale.bpm(80, 120).exactBpm(100));
	}

	// a quarter (960 ticks) at 120 bpm: 1 s at 50%, 666666.67 at 90 bpm; a 4/4 measure at 150%: 1333333.33
	@Test
	public void ticksLastTheWrittenTimeOverTheScaleRoundedDownOnce() {
		assertEquals("1000000 666666 1333333", TGTempoScale.percent(50).micros(960, tempo(120)) + " " + TGTempoScale.bpm(90, 120).micros(960, tempo(120)) + " "
			+ TGTempoScale.percent(150).micros(3840, tempo(120)));
	}

	// 500000 microseconds a quarter at 120 bpm
	@Test
	public void aQuarterLastsTheWrittenTimeOverTheScaleRoundedDown() {
		assertEquals("1000000 666666 500000 333333 769230", TGTempoScale.percent(50).usq(tempo(120)) + " " + TGTempoScale.bpm(90, 120).usq(tempo(120))
			+ " " + TGTempoScale.bpm(120, 120).usq(tempo(120)) + " " + TGTempoScale.percent(150).usq(tempo(120)) + " " + TGTempoScale.percent(65).usq(tempo(120)));
	}

	// the desktop's smooth scroll's formula for a span at the Percentage of Tempo (TablatureScrollPlaying.updateSpeed,
	// before it read a scale), for spans of up to 10 s
	@Test
	public void aPercentLastsAsLongAsTheSmoothScrollReckonedForEveryPercentAndSpan() {
		assertEquals(0, differ(0, 10000, (ms, percent) -> TGTempoScale.percent(percent).millis(ms) == ms * 100 / percent));
	}

	// a 4/4 measure at 120 bpm lasts 2000 ms: 2500 at 80%, 3333.33 at 72 bpm, 1333.33 at 150%; nothing lasts nothing
	@Test
	public void aSpanLastsTheWrittenTimeOverTheScaleRoundedDown() {
		assertEquals("2500 3333 1333 0", TGTempoScale.percent(80).millis(2000) + " " + TGTempoScale.bpm(72, 120).millis(2000) + " "
			+ TGTempoScale.percent(150).millis(2000) + " " + TGTempoScale.percent(80).millis(0));
	}

	@Test
	public void aBpmScaleIsTheBpmOverTheWrittenBpm() {
		assertEquals("45 30 90 180", TGTempoScale.bpm(45, 90).bpm(90) + " " + TGTempoScale.bpm(45, 90).bpm(60) + " " + TGTempoScale.bpm(90, 60).bpm(60)
			+ " " + TGTempoScale.bpm(90, 60).bpm(120));
	}

	// 120 at 65% is 78; 97 at 50% is 48.5, heard as 49; 97 at 33% is 32.01, heard as 32; 100 at 2/3 is 66.7, heard as 67
	@Test
	public void aTempoIsHeardAsTheNearestWholeBpm() {
		assertEquals("78 49 32 67", TGTempoScale.percent(65).bpm(120) + " " + TGTempoScale.percent(50).bpm(97) + " " + TGTempoScale.percent(33).bpm(97)
			+ " " + TGTempoScale.bpm(80, 120).bpm(100));
	}

	@Test
	public void scalesOfTheSameFractionAreEqual() {
		assertEquals("true true true", TGTempoScale.percent(50).equals(TGTempoScale.bpm(60, 120)) + " "
			+ (TGTempoScale.percent(50).hashCode() == TGTempoScale.bpm(45, 90).hashCode()) + " " + TGTempoScale.percent(150).equals(TGTempoScale.bpm(3, 2)));
	}

	@Test
	public void scalesOfAnotherFractionOrNoScaleAreNotEqual() {
		TGTempoScale half = TGTempoScale.percent(50);
		assertEquals("false false false false false", half.equals(TGTempoScale.percent(51)) + " " + half.equals(TGTempoScale.bpm(40, 120)) + " "
			+ half.equals(TGTempoScale.percent(150)) + " " + half.equals("1/2") + " " + half.equals(null));
	}

	@Test
	public void aScaleReadsAsItsFraction() {
		assertEquals("1/2 13/20 3/4 7/5 2/1", TGTempoScale.percent(50) + " " + TGTempoScale.percent(65) + " " + TGTempoScale.bpm(90, 120) + " " + TGTempoScale.bpm(140, 100)
			+ " " + TGTempoScale.bpm(2, 1));
	}

	@Test
	public void aScaleIsAboveNothing() {
		assertEquals("refused refused refused refused", refused(() -> TGTempoScale.percent(0)) + " " + refused(() -> TGTempoScale.bpm(0, 120))
			+ " " + refused(() -> TGTempoScale.bpm(60, 0)) + " " + refused(() -> TGTempoScale.percent(-5)));
	}

	private static String refused(Runnable scale) {
		try {
			scale.run();
			return "accepted";
		} catch (IllegalArgumentException refused) {
			return "refused";
		}
	}

	// what a practised measure's tempo is told as: the scale in percent of the written tempo, to the nearest (a half
	// up), at least 1 (a practised measure's tempo is above 0)
	@Test
	public void aScaleIsReadInPercentToTheNearestAtLeastOne() {
		assertEquals(80, TGTempoScale.percent(80).inPercent());
		assertEquals(50, TGTempoScale.bpm(60, 120).inPercent());
		assertEquals(67, TGTempoScale.bpm(2, 3).inPercent());
		assertEquals(33, TGTempoScale.bpm(1, 3).inPercent());
		assertEquals(13, TGTempoScale.bpm(1, 8).inPercent());
		assertEquals(1, TGTempoScale.bpm(1, 400).inPercent());
		assertEquals(1, TGTempoScale.bpm(1, 200).inPercent());
		assertEquals(2, TGTempoScale.bpm(3, 200).inPercent());
	}
}
