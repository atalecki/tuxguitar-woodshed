package app.tuxguitar.audio.ui;

import java.util.Optional;

import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Tools > Takes...: the Takes window on the audio track at the caret (else the one it showed last, else the first).
 */
public class TGTakesToolPlugin extends TGAudioToolPlugin {

	public TGTakesToolPlugin() {
		super("audio.takes");
	}

	protected void doAction(TGContext context) {
		TGTakesWindow.getInstance(context).showAtCaret(Optional.ofNullable(caretTrack()).map(TGTrack::getNumber).orElse(0));
	}
}
