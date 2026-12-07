package app.tuxguitar.player.base;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.practice.history.MemoryHistoryStore;
import app.tuxguitar.practice.history.TGPracticeJournal;

/**
 * What a practice session played live leaves in the song's practice history (MidiPlayer.practise tells the journal's
 * sink): each measure a turn has sounded to its end, as long as it lasts at the tempo heard, on the day the clock
 * reads; not a Count In, not a measure cut short by Stop, Pause or a move of the position, and nothing when the song
 * just plays. As LivePracticeFixture plays it: 4 measures of 4/4 at 120 bpm, 2 seconds (172.3 blocks) each, as is each
 * turn's Count In. A line is the 4 measures.
 */
public class TestMidiPlayerPractised {

	private static final long SEED = 1;
	// blocks of a measure, and of a Count In: 88200 frames
	private static final double MEASURE = 4.0 * LivePracticeFixture.BEAT / LivePracticeFixture.BLOCK;

	private final LivePracticeFixture live = new LivePracticeFixture();
	private final MidiPlayer player = live.player;
	private final TGPracticeSettings settings = new TGPracticeSettings();
	private final TGPracticeJournal journal = TGPracticeJournal.getInstance(live.song.context);

	public TestMidiPlayerPractised() {
		journal.setStore(new MemoryHistoryStore());
		journal.setClock(Clock.fixed(Instant.parse("2026-03-01T12:00:00Z"), ZoneOffset.UTC));
	}

	// "m1 2000 at 100%, m2 2000 at 100%": the song's practised measures
	private String practised() throws IOException {
		return journal.read(live.song.song).getPractised().stream().map(entry -> "m" + entry.getMeasure() + " " + entry.getMillis() + " at " + entry.getTempoPercent() + "%")
			.collect(Collectors.joining(", "));
	}

	// starts 1 turn of the units of the kind, from the first to the last of them
	private void practise(TGPracticeUnitKind kind, int from, int to) throws MidiPlayerException, TGPracticeRefusal {
		settings.setUnit(kind);
		settings.setPool(from, to);
		settings.setTurns(1);
		player.practise(TGPracticeSession.start(settings, live.song.song), SEED);
		live.run();
	}

	private static int blocks(double measures) {
		return (int) Math.round(measures * MEASURE);
	}

	@Test
	public void aTurnPlayedToItsEndLeavesItsMeasure() throws Exception {
		practise(TGPracticeUnitKind.MEASURE, 2, 2);
		live.blocksToTheEnd();
		assertEquals("m2 2000 at 100%", practised());
		assertEquals("2026-03-01", journal.read(live.song.song).getPractised().get(0).getDate().toString());
	}

	@Test
	public void everyPlayOfATurnCountsAgain() throws Exception {
		settings.setPlaysPerTurn(3);
		practise(TGPracticeUnitKind.MEASURE, 2, 2);
		live.blocksToTheEnd();
		assertEquals("m2 6000 at 100%", practised());
	}

	@Test
	public void aTurnAtHalfTheTempoLastsTwiceAsLong() throws Exception {
		settings.setTempo(50);
		practise(TGPracticeUnitKind.MEASURE, 2, 2);
		live.blocksToTheEnd();
		assertEquals("m2 4000 at 50%", practised());
	}

	@Test
	public void everyMeasureOfALineCounts() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocksToTheEnd();
		assertEquals("m1 2000 at 100%, m2 2000 at 100%, m3 2000 at 100%, m4 2000 at 100%", practised());
	}

	// the Count In, then nearly the whole measure: nothing has sounded to its end
	@Test
	public void aMeasureStillPlayingIsNotCountedNorIsTheCountIn() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocks(blocks(1.9));
		assertEquals("", practised());
	}

	@Test
	public void aMeasureIsCountedOnceItHasSoundedToItsEndWhileTheTurnPlaysOn() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocks(blocks(2.1));
		assertEquals("m1 2000 at 100%", practised());
		live.blocks(blocks(1));
		assertEquals("m1 2000 at 100%, m2 2000 at 100%", practised());
	}

	// stopped in the line's third measure: the two before it count, the one cut short does not
	@Test
	public void stopLeavesTheMeasuresFinishedBeforeIt() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocks(blocks(3.5));
		player.stop();
		live.blocks(blocks(2));
		assertEquals("m1 2000 at 100%, m2 2000 at 100%", practised());
	}

	// moved to measure 4 in the line's second measure: the session ends there, and the song playing on counts nothing
	@Test
	public void movingThePositionCutsTheMeasureShortAndTheSongPlayingOnCountsNothing() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocks(blocks(2.5));
		player.setTickPosition(live.song.start(4));
		live.blocksToTheEnd();
		assertEquals("m1 2000 at 100%", practised());
	}

	// paused in the line's second measure: Play plays the line again from its Count In, so measure 1 sounds twice, and
	// the measure paused in counts once, when it has played through
	@Test
	public void aPassPausedInPlaysAgainAndCountsWhatSoundsToItsEnd() throws Exception {
		practise(TGPracticeUnitKind.LINE, 1, 1);
		live.blocks(blocks(2.5));
		player.pause();
		assertEquals("m1 2000 at 100%", practised());
		live.playAgain();
		live.blocks(blocks(1.5));
		assertEquals("m1 2000 at 100%", practised());
		live.blocksToTheEnd();
		assertEquals("m1 4000 at 100%, m2 2000 at 100%, m3 2000 at 100%, m4 2000 at 100%", practised());
	}

	@Test
	public void aMeasurePausedInCountsOnceItHasPlayedThrough() throws Exception {
		practise(TGPracticeUnitKind.MEASURE, 2, 2);
		live.blocks(blocks(1.5));
		player.pause();
		live.playAgain();
		live.blocksToTheEnd();
		assertEquals("m2 2000 at 100%", practised());
	}

	// a turn of beats 1 to 4 of measure 1 plays them and their joint, measure 2's first beat: each for its measure
	@Test
	public void aTurnOfBeatsCountsTheBeatsAndTheirJointEachForItsMeasure() throws Exception {
		settings.setUnitsPerBlock(4);
		practise(TGPracticeUnitKind.BEAT, 1, 1);
		live.blocksToTheEnd();
		assertEquals("m1 2000 at 100%, m2 500 at 100%", practised());
	}

	// two steps of measure 1, at 50% and 100%, each its own Count In
	@Test
	public void aClickUpCountsEachStepsMeasuresAtTheStepsTempo() throws Exception {
		TGClickUpSettings clickUp = new TGClickUpSettings();
		clickUp.setPassageFrom(1);
		clickUp.setPassageTo(1);
		clickUp.setStart(50);
		clickUp.setGoal(100);
		clickUp.setIncrement(50);
		player.practise(TGClickUpLadder.of(clickUp, live.song.song).course(player.getCountDown()::clicks));
		live.run();
		live.blocksToTheEnd();
		assertEquals("m1 4000 at 50%, m1 2000 at 100%", practised());
	}

	@Test
	public void theSongJustPlayingCountsNothing() throws Exception {
		player.play();
		live.run();
		live.blocksToTheEnd();
		assertEquals("", practised());
	}
}
