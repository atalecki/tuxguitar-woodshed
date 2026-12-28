package app.tuxguitar.app.action.impl.layout;

import app.tuxguitar.graphics.control.TGLayout;
import app.tuxguitar.util.TGContext;

public class TGToggleHighlightPlayedBeatAction extends TGToggleLayoutStyleAction {

	public static final String NAME = "action.transport.highlight-played-beat";

	public TGToggleHighlightPlayedBeatAction(TGContext context) {
		super(context, NAME, TGLayout.HIGHLIGHT_PLAYED_BEAT);
	}

}
