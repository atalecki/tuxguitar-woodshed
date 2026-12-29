package app.tuxguitar.audio.action;

import java.util.function.BooleanSupplier;

import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.util.TGContext;

/**
 * While a calibration has the audio device to itself, nothing starts to play, record or practise: the action manager
 * refuses those actions, and those the app names (its own Play).
 */
public final class TGCalibrationVeto extends TGActionVeto {

	private TGCalibrationVeto(BooleanSupplier underWay) {
		super(underWay, "a calibration is under way", TGPlayAction.NAME, TGRecordAction.NAME, TGTransportPractiseAction.NAME, TGTransportClickUpAction.NAME);
	}

	// registered with the context's action manager; underWay: whether a calibration is
	public static TGCalibrationVeto register(TGContext context, BooleanSupplier underWay) {
		TGCalibrationVeto veto = new TGCalibrationVeto(underWay);
		TGActionManager.getInstance(context).addInterceptor(veto);
		return veto;
	}
}
