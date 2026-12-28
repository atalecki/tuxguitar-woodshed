package app.tuxguitar.editor.action.note;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;

/**
 * Pins TGChangeTiedNoteAction with no note at the caret: it adds a tied note on the caret string, at the fret of the
 * note it is tied to, taking its harmonic. That note has to be on the same string of the beat before. In free edition
 * mode the tied note is added anyway, without harmonic, at the fret of the nearest note before on the string, or 0
 * when a rest or the song start comes first. (TestTiedNotes pins the action on the caret note.)
 *
 * The first measure holds four quarter beats, the second one; a beat reads back as its notes, each followed by "~"
 * when tied and "h" when it has a harmonic.
 */
public class TestChangeTiedNoteAction {

	private static final int VELOCITY = 47;

	private final SongActionFixture fixture = new SongActionFixture();
	private final TGBeat first;
	private final TGBeat second;
	private final TGBeat third;
	private final TGBeat fourth;
	private final TGBeat nextMeasure;

	public TestChangeTiedNoteAction() {
		fixture.measureCount(2);
		TGMeasure measure = fixture.song.getTrack(0).getMeasure(0);
		first = fixture.beat(measure, 0);
		second = fixture.beat(measure, 1);
		third = fixture.beat(measure, 2);
		fourth = fixture.beat(measure, 3);
		nextMeasure = fixture.beat(fixture.song.getTrack(0).getMeasure(1), 0);
		fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_VELOCITY, VELOCITY);
		fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_DURATION, duration(TGDuration.QUARTER));
	}

	private TGDuration duration(int value) {
		TGDuration duration = fixture.songManager.getFactory().newDuration();
		duration.setValue(value);
		return duration;
	}

	private void harmonicNote(TGBeat beat, int string, int fret) {
		TGEffectHarmonic harmonic = fixture.songManager.getFactory().newEffectHarmonic();
		harmonic.setType(TGEffectHarmonic.TYPE_NATURAL);
		fixture.note(beat, string, fret).getEffect().setHarmonic(harmonic);
	}

	// the beat, after a tied note was asked for on its string 3
	private String tieAt(TGBeat beat) {
		fixture.caret(beat, 3);
		fixture.execute(new TGChangeTiedNoteAction(fixture.context));
		return SongActionFixture.describe(beat, TestChangeTiedNoteAction::tieAndHarmonic);
	}

	private String tieInFreeEditionModeAt(TGBeat beat) {
		fixture.songManager.setFreeEditionMode(true);
		return tieAt(beat);
	}

	private static String tieAndHarmonic(TGNote note) {
		return (note.isTiedNote() ? "~" : "") + (note.getEffect().isHarmonic() ? "h" : "");
	}

	@Test
	public void theTiedNoteTakesTheFretOfTheNoteBefore() {
		fixture.note(first, 3, 5);

		assertEquals("s3f5~", tieAt(second));
	}

	@Test
	public void theTiedNoteTakesTheGivenVelocity() {
		fixture.note(first, 3, 5);

		tieAt(second);

		assertEquals(VELOCITY, second.getVoice(0).getNote(0).getVelocity());
	}

	@Test
	public void theTiedNoteTakesTheHarmonicOfTheNoteBefore() {
		harmonicNote(first, 3, 12);

		assertEquals("s3f12~h", tieAt(second));
	}

	@Test
	public void theTiedNoteIsTiedAcrossTheBarLine() {
		fixture.note(fourth, 3, 5);

		assertEquals("s3f5~", tieAt(nextMeasure));
	}

	@Test
	public void withoutANoteOnTheStringInTheBeatBeforeNothingIsAdded() {
		fixture.note(first, 3, 5);
		fixture.note(second, 2, 7);

		assertEquals("", tieAt(third));
	}

	@Test
	public void inFreeEditionModeTheHarmonicIsNotTaken() {
		harmonicNote(first, 3, 12);

		assertEquals("s3f12~", tieInFreeEditionModeAt(second));
	}

	@Test
	public void inFreeEditionModeTheFretIsOfTheNearestNoteBeforeOnTheString() {
		fixture.note(second, 3, 4);
		fixture.note(third, 3, 5);
		fixture.note(fourth, 2, 7);

		assertEquals("s3f5~", tieInFreeEditionModeAt(nextMeasure));
	}

	@Test
	public void inFreeEditionModeANoteBeforeARestIsNotLookedFor() {
		fixture.note(first, 3, 5);

		assertEquals("s3f0~", tieInFreeEditionModeAt(third));
	}
}
