package app.tuxguitar.audio;

import java.util.OptionalInt;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The input channel (from 1) chosen to record from on each input device, by its name, while the device has that
 * channel. Kept in TuxGuitar's configuration.
 */
final class TGRecordInputs {

	// followed by the device; alone, that of the one device kept before each had its own
	static final String CHANNEL = "audio.record.input-channel";
	private static final String ONLY_DEVICE = "audio.record.input-device";
	private static final int NONE = 0;

	private final TGContext context;

	TGRecordInputs(TGContext context) {
		this.context = context;
	}

	private static String key(String device) {
		return CHANNEL + "." + device;
	}

	// the channel to record from on the device of so many input channels; none when it has to be asked
	OptionalInt get(String device, int channels) {
		int channel = read(TGAudioConfig.read(this.context), device);
		return (channel != NONE && channel <= channels ? OptionalInt.of(channel) : OptionalInt.empty());
	}

	private static int read(TGConfigManager config, String device) {
		return config.getIntegerValue(key(device), device.equals(TGKeptDeviceNames.trimmed(config.getStringValue(ONLY_DEVICE, ""))) ? config.getIntegerValue(CHANNEL, NONE) : NONE);
	}

	void set(String device, int channel) {
		TGAudioConfig.keep(this.context, config -> config.setValue(key(device), channel));
	}
}
