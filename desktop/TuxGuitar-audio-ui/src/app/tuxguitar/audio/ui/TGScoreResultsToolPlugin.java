package app.tuxguitar.audio.ui;

import app.tuxguitar.util.TGContext;

/**
 * Tools > Score Results...: the Results window with the song's latest result (the take scored last).
 */
public class TGScoreResultsToolPlugin extends TGAudioToolPlugin {

	public TGScoreResultsToolPlugin() {
		super("audio.scoring.results");
	}

	protected void doAction(TGContext context) {
		TGScoreResultsWindow.getInstance(context).showLatest();
	}
}
