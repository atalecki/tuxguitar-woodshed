package app.tuxguitar.graphics.control;

import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIPainter;

/**
 * A note's own colour, as its layout's controller gives it (TGController.getNoteColor: a take's verdict while that
 * take's result is shown), painted over the style the layout has just set, unless the note is playing (the play colour
 * shows then): the foreground, and the background too when the note is filled (a path, a note head).
 */
final class TGNoteOwnColor {

	private TGNoteOwnColor() {
	}

	static void over(TGLayout layout, UIPainter painter, TGNote note, boolean playing, boolean filled) {
		UIColor own = (playing ? null : layout.getComponent().getNoteColor(note));
		if (own != null) {
			painter.setForeground(own);
			background(painter, own, filled);
		}
	}

	private static void background(UIPainter painter, UIColor own, boolean filled) {
		if (filled) {
			painter.setBackground(own);
		}
	}
}
