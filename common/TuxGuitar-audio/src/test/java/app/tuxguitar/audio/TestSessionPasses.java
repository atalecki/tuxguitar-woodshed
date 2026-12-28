package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.practice.TGTempoScale;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;

/**
 * The whole passes of a practice session played live (TGSessionPasses), followed a stretch at a time: a song of 4
 * measures of 4/4 at 120 bpm (a measure 88200 samples at 44100 Hz); a session's turns each measure 1 after a Count In of
 * 4 clicks, so a turn lasts 176400 samples, its measure the second half. The input reaches the device a round trip of
 * 100 frames after what plays. A pass is read "<first>-<last> from <frame> x<frames>".
 */
public class TestSessionPasses {

	private static final int RATE = 44100;
	private static final int TURN = 176400;
	private static final int MEASURE = 88200;
	private static final int ROUND_TRIP = 100;

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGSessionPasses passes = new TGSessionPasses();

	public TestSessionPasses() {
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
	}

	// so many turns of measure 1, one after the other
	private TGTimeline turns(int count) {
		List<TGTurn> turns = new ArrayList<TGTurn>();
		for (int turn = 0; turn < count; turn++) {
			turns.add(TGTurn.unit(song, TGPracticeSpan.measures(song.getMeasureHeader(0), song.getMeasureHeader(0)), turn, TGTempoScale.percent(100), header -> 4, RATE));
		}
		return TGTimeline.of(song, turns, RATE);
	}

	private String delivered(long upTo) {
		return passes.delivered(upTo).stream().map(pass -> pass.getFirst() + "-" + pass.getLast() + " from " + pass.getFrom() + " x" + pass.getCount())
			.collect(Collectors.joining(", "));
	}

	// played from the frame 1000 to the end of the turn: its measure is due once the input has reached the device a round
	// trip past its end, not a frame before
	@Test
	public void aPassPlayedWholeIsDueOnceItsInputIsDelivered() {
		passes.played(turns(1), false, 1000, 0, TURN, ROUND_TRIP);

		assertEquals(" | 0-0 from 89300 x88200 | ", delivered(1000 + TURN + ROUND_TRIP - 1) + " | " + delivered(1000 + TURN + ROUND_TRIP) + " | " + delivered(Long.MAX_VALUE));
	}

	// played to half way through its measure, then the song stopped (Stop, Pause): it is in none, nor once played on
	@Test
	public void aPassCutShortIsInNone() {
		TGTimeline timeline = turns(1);
		passes.played(timeline, false, 0, 0, MEASURE + MEASURE / 2, ROUND_TRIP);
		passes.stopped();
		passes.played(timeline, true, MEASURE + MEASURE / 2, MEASURE + MEASURE / 2, MEASURE / 2, ROUND_TRIP);

		assertEquals("", delivered(Long.MAX_VALUE));
	}

	// half way through its measure a new timeline starts (Play after Pause, Repeat step): the pass under way is in none,
	// and the pass played again on it, from its Count In at the frame 300000, is due
	@Test
	public void aNewStartDropsThePassUnderWayAndPlaysItsOwn() {
		passes.played(turns(1), false, 0, 0, MEASURE + MEASURE / 2, ROUND_TRIP);
		passes.played(turns(1), false, 300000, 0, TURN, ROUND_TRIP);

		assertEquals("0-0 from 388300 x88200", delivered(Long.MAX_VALUE));
	}

	// a run that starts after a pass's measure has started (in it) does not take it, only the passes after it
	@Test
	public void aRunStartedInAPassTakesOnlyThePassesAfterIt() {
		passes.played(turns(2), false, 0, MEASURE + 10, TURN + TURN - (MEASURE + 10), ROUND_TRIP);

		assertEquals("1-1 from 176490 x88200", delivered(Long.MAX_VALUE));
	}

	// the next turn laid while the first plays joins its run, going on from the same frame: each is due once whole
	@Test
	public void aTurnLaidMeanwhileJoinsTheRun() {
		passes.played(turns(1), false, 0, 0, TURN, ROUND_TRIP);
		String first = delivered(Long.MAX_VALUE);
		passes.played(turns(2), true, TURN, TURN, TURN, ROUND_TRIP);

		assertEquals("0-0 from 88300 x88200 | 1-1 from 264700 x88200", first + " | " + delivered(Long.MAX_VALUE));
	}

	// the song played (not a session's turn) is no pass
	@Test
	public void theSongIsNoPass() {
		TGTimeline song = new TGTimeline(this.song, TGSongTime.play(this.song, new app.tuxguitar.player.base.MidiPlayerMode(), 960, Long.MAX_VALUE, 1), RATE);
		passes.played(song, false, 0, 0, 4 * MEASURE, ROUND_TRIP);

		assertEquals("", delivered(Long.MAX_VALUE));
	}

	// the first frame still needed: none at first; in a run, where its next pass's input starts; with a pass due, where
	// its input starts; none once it is delivered and the run has stopped
	@Test
	public void theInputNeededStartsAtThePassesStillToCome() {
		long none = passes.neededFrom();
		passes.played(turns(2), false, 1000, 0, MEASURE, ROUND_TRIP);
		long running = passes.neededFrom();
		passes.played(turns(2), true, 1000 + MEASURE, MEASURE, MEASURE, ROUND_TRIP);
		passes.stopped();
		long due = passes.neededFrom();
		delivered(Long.MAX_VALUE);

		assertEquals(Long.MAX_VALUE + " 89300 89300 " + Long.MAX_VALUE, none + " " + running + " " + due + " " + passes.neededFrom());
	}

	// idle: no run, nothing due
	@Test
	public void itIsIdleWithNoRunAndNothingDue() {
		boolean before = passes.isIdle();
		passes.played(turns(1), false, 0, 0, TURN, ROUND_TRIP);
		boolean running = passes.isIdle();
		passes.stopped();
		boolean due = passes.isIdle();
		delivered(Long.MAX_VALUE);

		assertEquals("true false false true", before + " " + running + " " + due + " " + passes.isIdle());
	}
}
