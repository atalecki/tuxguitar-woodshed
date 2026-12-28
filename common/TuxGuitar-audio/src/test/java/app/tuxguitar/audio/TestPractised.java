package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.practice.TGPracticeGrouping;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSink;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.practice.TGPracticeUnit;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.practice.TGTempoScale;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGSong;

/**
 * What playing on a timeline leaves in the practice history (TGPractised): the measures a practice session's turns
 * played to the end of what they play of them, and the measures a take recorded to their end. The song has 4 measures
 * of 4/4 at 120 bpm: 2 seconds, 88200 samples, each.
 */
public class TestPractised {

	private static final int RATE = 44100;
	private static final int MEASURE_SAMPLES = 2 * RATE;
	private static final long QUARTER = TGDuration.QUARTER_TIME;

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final List<String> told = new ArrayList<String>();
	private final TGPracticeSink sink = (measure, tempoPercent, millis) -> told.add("m" + measure + " " + millis + " at " + tempoPercent + "%");

	public TestPractised() {
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
	}

	// a turn of the measures from one to another, at the tempo scale, after a Count In of 4 clicks
	private TGTurn line(int from, int to, TGTempoScale scale) {
		TGPracticeSpan span = TGPracticeSpan.measures(song.getMeasureHeader(from - 1), song.getMeasureHeader(to - 1));
		return TGTurn.unit(song, span, 0, scale, header -> 4, RATE);
	}

	private String session(TGTimeline played) {
		TGPractised.session(played, sink);
		return String.join(", ", told);
	}

	// the song played from a tick of measure 1 to another, at the percent
	private TGTimeline played(long start, long stop, int percent) {
		MidiPlayerMode mode = new MidiPlayerMode();
		mode.setCurrentPercent(percent);
		long origin = song.getMeasureHeader(0).getStart();
		return new TGTimeline(song, TGSongTime.play(song, mode, origin + start, origin + stop, 1), RATE);
	}

	private String take(TGTimeline timeline, int first, int last) {
		TGPractised.take(timeline, first, last, sink);
		return String.join(", ", told);
	}

	@Test
	public void aSessionCountsEachMeasureATurnPlaysAtTheTurnsTempo() {
		assertEquals("m2 4000 at 50%, m3 4000 at 50%, m1 2000 at 100%",
			session(TGTimeline.of(song, Arrays.asList(line(2, 3, TGTempoScale.percent(50)), line(1, 1, TGTempoScale.percent(100))), RATE)));
	}

	// the Count In lasts 2 seconds: stopped half a measure into the second measure, the first has played to its end
	@Test
	public void aSessionDoesNotCountAMeasureItWasStoppedIn() {
		TGTimeline planned = TGTimeline.of(song, Arrays.asList(line(1, 2, TGTempoScale.percent(100))), RATE);
		assertEquals("m1 2000 at 100%", session(planned.until(2 * MEASURE_SAMPLES + MEASURE_SAMPLES / 2)));
	}

	@Test
	public void aSessionStoppedWhereAMeasureEndsCountsIt() {
		TGTimeline planned = TGTimeline.of(song, Arrays.asList(line(1, 2, TGTempoScale.percent(100))), RATE);
		assertEquals("m1 2000 at 100%", session(planned.until(2 * MEASURE_SAMPLES)));
	}

	@Test
	public void aSessionStoppedInItsCountInCountsNothing() {
		TGTimeline planned = TGTimeline.of(song, Arrays.asList(line(1, 2, TGTempoScale.percent(100))), RATE);
		assertEquals("", session(planned.until(MEASURE_SAMPLES / 2)));
	}

	// a turn of beats 3 and 4 of measure 1 and their joint, measure 2's first beat
	@Test
	public void aSessionCountsATurnOfBeatsAndItsJointEachForItsMeasure() throws TGPracticeRefusal {
		List<TGPracticeUnit> measure1 = TGPracticeGrouping.of(4, 4).units(TGPracticeUnitKind.BEAT, 1, 1, song, "transport.practice.refusal.pool");
		TGTurn beats = TGTurn.unit(song, TGPracticeSpan.of(song, measure1.get(2), measure1.get(3)), 0, TGTempoScale.percent(100), header -> 0, RATE);
		TGTimeline planned = TGTimeline.of(song, Arrays.asList(beats), RATE);
		assertEquals("m1 1000 at 100%, m2 500 at 100%", session(planned));
		told.clear();
		assertEquals("m1 1000 at 100%", session(planned.until(RATE + RATE / 4)));
	}

	// the song just playing is no session: its measures belong to no turn of a unit
	@Test
	public void theSongPlayingIsNoSession() {
		assertEquals("", session(played(0, 8 * QUARTER, 100)));
	}

	@Test
	public void aTakeCountsEachMeasureItRecordedAtTheTempoRecordedAt() {
		TGTimeline timeline = played(0, 8 * QUARTER, 80);
		assertEquals("m1 2500 at 80%, m2 2500 at 80%", take(timeline, 0, timeline.count() - 1));
	}

	@Test
	public void aTakeCountsItsOwnMeasuresOnly() {
		TGTimeline timeline = played(0, 12 * QUARTER, 100);
		assertEquals("m2 2000 at 100%", take(timeline, 1, 1));
	}

	// from beat 3 of measure 1 to beat 3 of measure 3: the rest of measure 1, measure 2, and not measure 3
	@Test
	public void aTakeCountsTheRestOfTheMeasureItStartsInAndNotTheMeasureItStopsIn() {
		TGTimeline timeline = played(2 * QUARTER, 10 * QUARTER, 100);
		assertEquals("m1 1000 at 100%, m2 2000 at 100%", take(timeline, 0, timeline.count() - 1));
	}
}
