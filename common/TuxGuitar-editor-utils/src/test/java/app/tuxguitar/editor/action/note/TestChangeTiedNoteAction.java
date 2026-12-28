package app.tuxguitar.editor.action.note;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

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
		fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_DURATION, fixture.duration(TGDuration.QUARTER));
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

	private static String tieAndHarmonic(TGNote note) {
		return mark(note.isTiedNote(), "~") + mark(note.getEffect().isHarmonic(), "h");
	}

	private static String mark(boolean shown, String mark) {
		return (shown ? mark : "");
	}

	// a table case: the notes are put in the song, giving the caret beat, which reads as expected once tied
	private static DynamicTest tied(String name, String expected, Function<TestChangeTiedNoteAction, TGBeat> notes) {
		return SongActionFixture.reads(name, expected, () -> {
			TestChangeTiedNoteAction song = new TestChangeTiedNoteAction();
			return song.tieAt(notes.apply(song));
		});
	}

	private static DynamicTest tiedInFreeEditionMode(String name, String expected, Function<TestChangeTiedNoteAction, TGBeat> notes) {
		return tied("in free edition mode, " + name, expected, song -> {
			song.fixture.songManager.setFreeEditionMode(true);
			return notes.apply(song);
		});
	}

	@TestFactory
	public Stream<DynamicTest> addingATiedNote() {
		return Stream.of(
				tied("the fret is of the note before", "s3f5~", song -> {
					song.fixture.note(song.first, 3, 5);
					return song.second;
				}),
				tied("the harmonic is of the note before", "s3f12~h", song -> {
					song.harmonicNote(song.first, 3, 12);
					return song.second;
				}),
				tied("the note before can be across the bar line", "s3f5~", song -> {
					song.fixture.note(song.fourth, 3, 5);
					return song.nextMeasure;
				}),
				tied("nothing is added without a note on the string in the beat before", "", song -> {
					song.fixture.note(song.first, 3, 5);
					song.fixture.note(song.second, 2, 7);
					return song.third;
				}),
				tiedInFreeEditionMode("the harmonic is not taken", "s3f12~", song -> {
					song.harmonicNote(song.first, 3, 12);
					return song.second;
				}),
				tiedInFreeEditionMode("the fret is of the nearest note before on the string", "s3f5~", song -> {
					song.fixture.note(song.second, 3, 4);
					song.fixture.note(song.third, 3, 5);
					song.fixture.note(song.fourth, 2, 7);
					return song.nextMeasure;
				}),
				tiedInFreeEditionMode("a note before a rest is not looked for", "s3f0~", song -> {
					song.fixture.note(song.first, 3, 5);
					return song.third;
				}));
	}

	@Test
	public void theTiedNoteTakesTheGivenVelocity() {
		fixture.note(first, 3, 5);

		tieAt(second);

		assertEquals(VELOCITY, second.getVoice(0).getNote(0).getVelocity());
	}
}
