package app.tuxguitar.app.action.impl.layout;

import app.tuxguitar.graphics.control.TGLayout;
import app.tuxguitar.util.TGContext;

public class TGToggleContinuousScrollingAction extends TGToggleLayoutStyleAction {

	public static final String NAME = "action.transport.continuous-scroll";

	public TGToggleContinuousScrollingAction(TGContext context) {
		super(context, NAME, TGLayout.CONTINUOUS_SCROLL);
	}

}
