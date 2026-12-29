package app.tuxguitar.audio;

import java.util.List;
import java.util.stream.Collectors;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The device names in the keys of the settings kept per device (TGRecordingOffsets, TGRecordInputs). An older TuxGuitar
 * kept a name with its outer spaces, which a device has no more (TGAudioDeviceInfo): what is kept so goes to the name
 * without them.
 */
final class TGKeptDeviceNames {

	private static final String OFFSET = TGRecordingOffsets.KEY + ".";
	private static final String CHANNEL = TGRecordInputs.CHANNEL + ".";

	private TGKeptDeviceNames() {
	}

	static void trim(TGContext context) {
		if (!findPadded(TGAudioConfig.read(context)).isEmpty()) {
			TGAudioConfig.keep(context, config -> findPadded(config).forEach(key -> move(config, key)));
		}
	}

	private static List<String> findPadded(TGConfigManager config) {
		return config.getProperties().getStringKeys().stream().filter(key -> !trimmedKey(key).equals(key)).collect(Collectors.toList());
	}

	// what was kept since for the name without spaces stays
	private static void move(TGConfigManager config, String key) {
		config.setValue(trimmedKey(key), config.getStringValue(trimmedKey(key), config.getStringValue(key)));
		config.remove(key);
	}

	private static String trimmedKey(String key) {
		if (key.startsWith(OFFSET)) {
			return key.replaceAll("\\s*/\\s*", "/").trim();
		}
		return (key.startsWith(CHANNEL) ? CHANNEL + trimmed(key.substring(CHANNEL.length())) : key);
	}

	// "<name> (<host API>)", the name without outer spaces
	static String trimmed(String device) {
		return device.replaceAll("\\s+(\\([^()]*\\))$", " $1").trim();
	}
}
