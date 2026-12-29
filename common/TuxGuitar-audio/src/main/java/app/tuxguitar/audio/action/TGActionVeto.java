package app.tuxguitar.audio.action;

import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionInterceptor;
import app.tuxguitar.util.log.TGLog;

/**
 * While something is under way the action manager refuses the actions named here (an intercepted action does not run, so
 * it reports no success and makes no undo step); the log says why.
 */
public abstract class TGActionVeto implements TGActionInterceptor {

	private final TGLog log = TGLog.get(this.getClass());
	private final BooleanSupplier underWay;
	private final String why;
	private final Set<String> refused = ConcurrentHashMap.newKeySet();
	// the actions refused: those named, and those of the rules an app gave
	private volatile Predicate<String> rule = this.refused::contains;

	// why: as the log reads it
	TGActionVeto(BooleanSupplier underWay, String why, String... actionIds) {
		this.underWay = underWay;
		this.why = why;
		this.refuse(actionIds);
	}

	// these actions are refused too
	public final void refuse(String... actionIds) {
		this.refused.addAll(Arrays.asList(actionIds));
	}

	// the actions the rule names are refused too
	public final void refuse(Predicate<String> rule) {
		this.rule = this.rule.or(rule);
	}

	public final boolean intercept(String id, TGActionContext context) {
		boolean refuses = (this.underWay.getAsBoolean() && this.rule.test(id));
		if (refuses) {
			this.log.info("action " + id + " refused: " + this.why);
		}
		return refuses;
	}
}
