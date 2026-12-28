package app.tuxguitar.app.action.impl.layout;

import app.tuxguitar.graphics.control.TGLayout;
import app.tuxguitar.util.TGContext;

public class TGTogglePlayCursorAction extends TGToggleLayoutStyleAction {

	public static final String NAME = "action.transport.play-cursor";

	public TGTogglePlayCursorAction(TGContext context) {
		super(context, NAME, TGLayout.PLAY_CURSOR);
	}

}
