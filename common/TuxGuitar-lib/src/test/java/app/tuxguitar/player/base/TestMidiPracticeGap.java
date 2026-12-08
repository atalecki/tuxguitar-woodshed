package app.tuxguitar.player.base;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;

/**
 * The gap after a try of interleaved click-up adapting to my scores, as MidiPractice lays it out in its sequence, tick
 * by tick: the sequence held on (first after the try, stating its tempo, then on) while the course is undecided, the try
 * decided laid after it, a try overdue counted as made, the turn shown in the gap, and the session over once climbed.
 *
 * The song has 4 measures of 4/4 at 120 bpm; the passage is measure 1, from 50% to 100% by 50%, 1 pass a step, a
 * Count In of 4 clicks: step 1 from tick 960 to 8640; at 50% a second lasts 960 ticks, so the hold reaches 1920 ticks
 * ahead once it is less than 960 ahead, and OVERDUE seconds are 19200 ticks.
 */
public class TestMidiPracticeGap {

	private static final long END = 8640;
	private static final long OVERDUE = MidiPractice.OVERDUE * 960L;

	private final TGSong song = new TGSongManager().newSong();
	private final List<MidiPracticeTurn> laid = new ArrayList<MidiPracticeTurn>();
	private final List<String> sequence = new ArrayList<String>();
	private final List<TGPracticePlan> overdue = new ArrayList<TGPracticePlan>();
	private TGPracticeCourse course;

	public TestMidiPracticeGap() {
		while (song.countMeasureHeaders() < 4) {
			new TGSongManager().addNewMeasureBeforeEnd(song);
		}
	}

	// the click-up started from tick 960, adapting or not; what is laid, and how far the sequence is held, kept
	private MidiPractice practice(boolean adapting) throws TGPracticeRefusal {
		TGClickUpSettings settings = new TGClickUpSettings();
		settings.setPassageFrom(1);
		settings.setPassageTo(1);
		settings.setStart(50);
		settings.setIncrement(50);
		settings.setAdapting(adapting);
		course = TGClickUpLadder.of(settings, song).course(header -> 4, 1);
		MidiPractice practice = new MidiPractice(course, song, (measure, ticks, scale) -> {
		}, overdue::add);
		practice.start(960, new MidiPractice.Sequence() {
			public void lay(MidiPracticeTurn pass, boolean first) {
				laid.add(pass);
				sequence.add("lay@" + pass.getStart());
			}

			public void holdAfter(MidiPracticeTurn pass, long tick) {
				sequence.add("after " + pass.getEnd() + " to " + tick);
			}

			public void holdTo(long tick) {
				sequence.add("to " + tick);
			}
		});
		return practice;
	}

	private TGPracticeAdapting adapting() {
		return course.getAdapting().get();
	}

	// the try laid last scores so
	private void scores(int score) {
		adapting().scored(new TGPassScore(laid.get(laid.size() - 1).getPlan().get(), score));
	}

	// held from the try's start, stating its tempo where it ends; on again only once less than a second is held ahead
	@Test
	public void theGapIsHeldAfterTheTryThenOnOnceLessThanASecondIsAhead() throws TGPracticeRefusal {
		MidiPractice practice = practice(true);
		practice.follow(960);
		practice.follow(1920);
		practice.follow(1921);
		assertEquals("[lay@960, after 8640 to 2880, to 3841]", sequence.toString());
	}

	// OVERDUE seconds after the try's end, not a tick before: the course and the one watching told; the try decided is
	// laid LEAD after the tick, and the gap after it (step 2 at 100%: 1920 ticks a second) held from its end again
	@Test
	public void aTryUndecidedOverdueSecondsAfterItsEndCountsAsMade() throws TGPracticeRefusal {
		MidiPractice practice = practice(true);
		practice.follow(END + OVERDUE - 1);
		String before = adapting().isDecided() + " " + overdue.size();
		practice.follow(END + OVERDUE);
		String told = adapting().isDecided() + " " + overdue.size();
		practice.follow(END + OVERDUE + 10);
		practice.follow(END + OVERDUE + 58);
		assertEquals("false 0 | true 1 | lay@" + (END + OVERDUE + 58) + ", after " + (END + OVERDUE + 58 + 7680) + " to " + (END + OVERDUE + 58 + 3840),
			before + " | " + told + " | " + String.join(", ", sequence.subList(sequence.size() - 2, sequence.size())));
	}

	// from the try's end on the turn shown is the gap; before it, the try
	@Test
	public void fromTheTrysEndTheTurnShownIsTheGap() throws TGPracticeRefusal {
		MidiPractice practice = practice(true);
		assertEquals("false true", practice.turn(END - 1).isScoring() + " " + practice.turn(END).isScoring());
	}

	// climbed, the session is over once the last try's end has sounded, not before; a session as written never is (its
	// sequence ends by itself)
	@Test
	public void climbedTheSessionIsOverOnceTheLastTrysEndHasSounded() throws TGPracticeRefusal {
		MidiPractice written = practice(false);
		String asWritten = String.valueOf(written.isOver(Long.MAX_VALUE));
		laid.clear();
		MidiPractice practice = practice(true);
		scores(95);
		practice.follow(END);
		scores(95);
		long end = laid.get(1).getEnd();
		assertEquals("false false true", asWritten + " " + practice.isOver(end - 1) + " " + practice.isOver(end));
	}
}
