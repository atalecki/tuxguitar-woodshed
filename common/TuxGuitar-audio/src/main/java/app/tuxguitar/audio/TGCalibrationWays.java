package app.tuxguitar.audio;

import app.tuxguitar.util.TGContext;

/**
 * The way the recording offset used last on each combination of audio devices was found, kept in TuxGuitar's configuration.
 */
final class TGCalibrationWays {

	// followed by a combination
	private static final String KEY = "audio.calibration.way.";

	private final TGContext context;

	TGCalibrationWays(TGContext context) {
		this.context = context;
	}

	TGCalibrationWay get(TGAudioDevices devices) {
		return TGCalibrationWay.fromKept(TGAudioConfig.read(this.context).getStringValue(KEY + devices.toKey()));
	}

	void set(TGAudioDevices devices, TGCalibrationWay way) {
		TGAudioConfig.keep(this.context, config -> config.setValue(KEY + devices.toKey(), way.toKept()));
	}
}
