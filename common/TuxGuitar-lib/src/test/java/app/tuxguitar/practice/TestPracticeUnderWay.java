package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;

/**
 * The session under way in a context (TGPracticeUnderWay): the course that began playing last, until it ends, and the
 * score of the pass it scored last (none until it scores one, and none again once another session begins: a score of a
 * session before it is not its own).
 */
public class TestPracticeUnderWay {

	private final TGContext context = new TGContext();

	private TGPracticeCourse course() throws TGPracticeRefusal {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setPool(1, 4);
		return TGPracticeSession.start(settings, PracticeSongs.song(4)).course(1, header -> 0);
	}

	@Test
	public void noSessionIsUnderWayBeforeOneBegins() {
		assertNull(TGPracticeUnderWay.getInstance(context).getCourse());
	}

	@Test
	public void theSessionBegunLastIsUnderWayUntilItEnds() throws TGPracticeRefusal {
		TGPracticeCourse first = course();
		TGPracticeCourse second = course();
		TGPracticeUnderWay.getInstance(context).begin(first);
		TGPracticeUnderWay.getInstance(context).begin(second);
		assertSame(second, TGPracticeUnderWay.getInstance(context).getCourse());
		second.end();
		assertNull(TGPracticeUnderWay.getInstance(context).getCourse());
	}

	@Test
	public void theLastScoreIsTheOneToldLastUntilAnotherSessionBegins() throws TGPracticeRefusal {
		TGPracticeUnderWay underWay = TGPracticeUnderWay.getInstance(context);
		TGPracticeCourse course = course();
		underWay.begin(course);
		String before = last(underWay);
		underWay.setLastScore(course, new TGPassScore(plan(2), 75));
		underWay.setLastScore(course, new TGPassScore(plan(3), 82));
		String told = last(underWay);
		underWay.begin(course());
		assertEquals("none | 3: 82 | none", before + " | " + told + " | " + last(underWay));
	}

	// the session that ended still says its last score (its last pass is scored after it ends); a score of a session
	// before the one begun last (scored late) is not the last one's
	@Test
	public void aScoreOfASessionBeforeTheOneBegunLastIsNotItsLastScore() throws TGPracticeRefusal {
		TGPracticeUnderWay underWay = TGPracticeUnderWay.getInstance(context);
		TGPracticeCourse first = course();
		underWay.begin(first);
		first.end();
		underWay.setLastScore(first, new TGPassScore(plan(2), 75));
		String ended = last(underWay);
		underWay.begin(course());
		underWay.setLastScore(first, new TGPassScore(plan(3), 82));
		assertEquals("2: 75 | none", ended + " | " + last(underWay));
	}

	private static String last(TGPracticeUnderWay underWay) {
		return underWay.getLastScore().map(TestPracticeUnderWay::read).orElse("none");
	}

	// a turn of the measure (from 1)
	private static TGPracticePlan plan(int measure) {
		TGPracticeUnit unit = new TGPracticeUnit(TGPracticeUnitKind.MEASURE, measure, measure, measure);
		return new TGPracticePlan(unit, unit, TGTempoScale.percent(100), 1, false, 0, false);
	}

	private static String read(TGPassScore score) {
		return score.getPlan().getFrom().getNumber() + ": " + score.getScore();
	}
}
