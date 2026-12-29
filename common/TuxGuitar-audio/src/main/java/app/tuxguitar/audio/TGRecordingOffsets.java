package app.tuxguitar.audio;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The recording offset of each combination of audio devices, in samples, kept in TuxGuitar's configuration: set by hand
 * or found by calibration; none until then. TuxGuitar kept one for all devices before: it goes to those chosen then.
 */
final class TGRecordingOffsets {

	// the one offset of an older TuxGuitar; followed by a combination, that combination's
	private static final String KEY = "audio.recording-offset";

	// the configuration as it is now: other settings of the module may have been kept since
	private final Supplier<TGConfigManager> config;

	TGRecordingOffsets(Supplier<TGConfigManager> config) {
		this.config = config;
	}

	// a device's name may hold any character, a separator's too
	private static String key(TGAudioDevices devices) {
		return KEY + "." + Stream.of(devices.getHostApi(), devices.getInput(), devices.getOutput()).map(name -> name.replace("%", "%25").replace("/", "%2F")).collect(Collectors.joining("/"));
	}

	OptionalInt get(TGAudioDevices devices) {
		return read(this.config.get(), key(devices));
	}

	private static OptionalInt read(TGConfigManager config, String key) {
		return (config.getStringValue(key) != null ? OptionalInt.of(config.getIntegerValue(key)) : OptionalInt.empty());
	}

	void set(TGAudioDevices devices, int samples) {
		TGConfigManager config = this.config.get();
		config.setValue(key(devices), samples);
		config.save();
	}

	// an older TuxGuitar's one offset becomes that of the devices chosen in it; it waits while they are not known. None
	// (0) was never set
	void adopt(Optional<TGAudioDevices> chosen) {
		TGConfigManager config = this.config.get();
		OptionalInt old = read(config, KEY);
		if (old.isPresent() && chosen.isPresent()) {
			if (old.getAsInt() != 0) {
				config.setValue(key(chosen.get()), old.getAsInt());
			}
			config.remove(KEY);
			config.save();
		}
	}
}
