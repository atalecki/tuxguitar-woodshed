package app.tuxguitar.audio.action;

import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionInterceptor;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;

/**
 * While a calibration has the audio device to itself, nothing starts to play, record or practise: the action manager
 * refuses those actions, and those the app names (its own Play).
 */
public final class TGCalibrationVeto implements TGActionInterceptor {

	private static final TGLog LOG = TGLog.get(TGCalibrationVeto.class);

	private final BooleanSupplier underWay;
	private final Set<String> refused = ConcurrentHashMap.newKeySet();

	private TGCalibrationVeto(BooleanSupplier underWay) {
		this.underWay = underWay;
		this.refuse(TGPlayAction.NAME, TGRecordAction.NAME, TGTransportPractiseAction.NAME, TGTransportClickUpAction.NAME);
	}

	// registered with the context's action manager; underWay: whether a calibration is
	public static TGCalibrationVeto register(TGContext context, BooleanSupplier underWay) {
		TGCalibrationVeto veto = new TGCalibrationVeto(underWay);
		TGActionManager.getInstance(context).addInterceptor(veto);
		return veto;
	}

	// these actions are refused too
	public void refuse(String... actionIds) {
		this.refused.addAll(Arrays.asList(actionIds));
	}

	public boolean intercept(String id, TGActionContext context) {
		boolean refuses = (this.underWay.getAsBoolean() && this.refused.contains(id));
		if (refuses) {
			LOG.info("action " + id + " refused: a calibration is under way");
		}
		return refuses;
	}
}
