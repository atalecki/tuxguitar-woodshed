package app.tuxguitar.audio.action;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticeRefusal;

/**
 * An adapting click-up's tries played offline one after the other (TGPractisedTries): the next plays while the course
 * has one decided, fewer than MOST have played and the stop sample is not reached; each joins what plays, told the one
 * playing along. The song has 2 measures of 4/4 at 120 bpm; the passage is measure 1 from 50% to 100% by 50%, no Count
 * In: a try at 50% lasts 176400 samples.
 */
public class TestPractisedTries {

	private static final long TRY = 176400;

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final List<Integer> told = new ArrayList<Integer>();
	private TGPracticeCourse course;

	public TestPractisedTries() throws TGPracticeRefusal {
		fixture.measureCount(2);
		course = course();
	}

	// the click-up's course, adapting, one track recorded
	private TGPracticeCourse course() throws TGPracticeRefusal {
		TGClickUpSettings settings = new TGClickUpSettings();
		settings.setPassageFrom(1);
		settings.setPassageTo(1);
		settings.setStart(50);
		settings.setIncrement(50);
		settings.setAdapting(true);
		return TGClickUpLadder.of(settings, fixture.song).course(header -> 0, 1);
	}

	private TGPracticeAdapting adapting() {
		return course.getAdapting().get();
	}

	private TGPractisedTries tries(long stop) {
		return new TGPractisedTries(fixture.song, 44100, stop, played -> told.add(played.turns()));
	}

	// the next try added, scoring so: where its measures start
	private int add(TGPractisedTries tries, int score) {
		int from = tries.add(course);
		adapting().scored(new TGPassScore(tries.played().planOf(from).get(), score));
		return from;
	}

	// missing every time, the tries go on up to MOST, no more; each told as it joins
	@Test
	public void missingEveryTimeAtMostMostTriesPlay() {
		TGPractisedTries tries = tries(Long.MAX_VALUE);
		int played = 0;
		for (; tries.goOn(adapting()); played++) {
			add(tries, 0);
		}
		assertEquals(TGPractisedTries.MOST + " " + TGPractisedTries.MOST + " " + told.get(TGPractisedTries.MOST - 1), played + " " + told.size() + " " + tries.played().turns());
	}

	// the stop sample where the first try ends: no try after it; a sample later, the next one plays, and what is heard
	// is cut there
	@Test
	public void noTryPlaysFromTheStopSampleOn() throws TGPracticeRefusal {
		TGPractisedTries atTheEnd = tries(TRY);
		add(atTheEnd, 95);
		String stopped = String.valueOf(atTheEnd.goOn(adapting()));
		course = course();
		TGPractisedTries after = tries(TRY + 1);
		add(after, 95);
		String goesOn = String.valueOf(after.goOn(adapting()));
		int from = add(after, 95);
		TGTimeline heard = after.heard();
		assertEquals("false true 1 2 true", stopped + " " + goesOn + " " + from + " " + heard.turns() + " " + (heard.length() < TRY + 1000 && heard.length() < after.played().length()));
	}

	// a try played and not yet decided after it, or the ladder climbed: no next try
	@Test
	public void undecidedOrClimbedNoTryFollows() {
		TGPractisedTries tries = tries(Long.MAX_VALUE);
		tries.add(course);
		String undecided = String.valueOf(tries.goOn(adapting()));
		adapting().scored(new TGPassScore(tries.played().planOf(0).get(), 95));
		add(tries, 95);
		assertEquals("false false 2", undecided + " " + tries.goOn(adapting()) + " " + tries.played().turns());
	}
}
