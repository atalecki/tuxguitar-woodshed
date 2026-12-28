package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGSong;

/**
 * What a practice sink is told of ticks that sounded (TGPracticeSink.sounded): the measure, the percent of its written
 * tempo it sounded at, and how long that lasted at it. The song's measures are 4/4 at 120 bpm: 2 seconds each.
 */
public class TestPracticeSink {

	private static final long MEASURE = 4 * TGDuration.QUARTER_TIME;

	private final TGSong song = PracticeSongs.song(3);
	private final List<String> told = new ArrayList<String>();
	private final TGPracticeSink sink = (measure, tempoPercent, millis) -> told.add("m" + measure + " " + millis + " ms at " + tempoPercent + "%");

	// all that was told so far, once so many ticks of the measure have sounded too
	private String sounded(int measure, long ticks, TGTempoScale scale) {
		sink.sounded(song.getMeasureHeader(measure - 1), ticks, scale);
		return told.toString();
	}

	@Test
	public void aMeasureIsToldAsLongAsItLastsAtTheWrittenTempo() {
		assertEquals("[m2 2000 ms at 100%]", sounded(2, MEASURE, TGTempoScale.percent(100)));
	}

	@Test
	public void aSlowerScaleLastsLongerAndIsToldAsItsPercent() {
		assertEquals("[m1 4000 ms at 50%]", sounded(1, MEASURE, TGTempoScale.percent(50)));
		assertEquals("[m1 4000 ms at 50%, m3 4000 ms at 50%]", sounded(3, MEASURE, TGTempoScale.bpm(60, 120)));
	}

	@Test
	public void aPartOfAMeasureIsToldAsLongAsThePartLasts() {
		assertEquals("[m1 500 ms at 100%]", sounded(1, TGDuration.QUARTER_TIME, TGTempoScale.percent(100)));
	}

	// 2 seconds at 150% last 1333.33 ms; a tick at 120 bpm lasts 0.52 ms
	@Test
	public void theTimeIsToldToTheNearestMillisecond() {
		assertEquals("[m1 1333 ms at 150%]", sounded(1, MEASURE, TGTempoScale.percent(150)));
		assertEquals("[m1 1333 ms at 150%, m1 2 ms at 100%]", sounded(1, 3, TGTempoScale.percent(100)));
	}

	@Test
	public void theMeasuresOwnTempoCounts() {
		song.getMeasureHeader(1).getTempo().setQuarterValue(60);
		assertEquals("[m2 4000 ms at 100%]", sounded(2, MEASURE, TGTempoScale.percent(100)));
	}

	// a tick at 1000% of 120 bpm lasts 0.05 ms; 2 ticks at 120 bpm last 1.04 ms
	@Test
	public void whatLastsNoMillisecondIsNotToldAndAMillisecondIs() {
		assertEquals("[]", sounded(1, 0, TGTempoScale.percent(100)));
		assertEquals("[]", sounded(1, 1, TGTempoScale.percent(1000)));
		assertEquals("[m1 1 ms at 100%]", sounded(1, 2, TGTempoScale.percent(100)));
	}
}
