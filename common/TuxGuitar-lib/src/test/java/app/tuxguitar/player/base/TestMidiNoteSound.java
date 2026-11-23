package app.tuxguitar.player.base;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGNote;

/**
 * The rules of how TuxGuitar sounds a note that MidiSequenceParser's notes do not reach: a note no longer than its
 * string's delay in a stroke.
 */
public class TestMidiNoteSound {

	@Test
	public void aNoteNoLongerThanItsStringsDelayInAStrokeKeepsItsLength() {
		TGNote note = new TGFactory().newNote();
		note.setString(2);
		int[] strokes = {0, 30};
		assertEquals(30, MidiNoteSound.strokeDuration(note, 30, strokes));
		assertEquals(1, MidiNoteSound.strokeDuration(note, 31, strokes));
		assertEquals(29, MidiNoteSound.strokeDuration(note, 29, strokes));
	}
}
