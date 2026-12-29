package app.tuxguitar.audio;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The recording offset of each combination of audio devices, in samples, kept in TuxGuitar's configuration: set by hand
 * or found by calibration; none until then. TuxGuitar kept one for all devices before: it goes to those chosen then.
 */
final class TGRecordingOffsets {

	// the one offset of an older TuxGuitar; followed by a combination, that combination's
	private static final String KEY = "audio.recording-offset";

	private final TGContext context;

	TGRecordingOffsets(TGContext context) {
		this.context = context;
	}

	// a device's name may hold any character, a separator's too
	private static String key(TGAudioDevices devices) {
		return KEY + "." + Stream.of(devices.getHostApi(), devices.getInput(), devices.getOutput()).map(name -> name.replace("%", "%25").replace("/", "%2F")).collect(Collectors.joining("/"));
	}

	OptionalInt get(TGAudioDevices devices) {
		return read(TGAudioConfig.read(this.context), key(devices));
	}

	private static OptionalInt read(TGConfigManager config, String key) {
		return (config.getStringValue(key) != null ? OptionalInt.of(config.getIntegerValue(key)) : OptionalInt.empty());
	}

	void set(TGAudioDevices devices, int samples) {
		TGAudioConfig.keep(this.context, config -> config.setValue(key(devices), samples));
	}

	// an older TuxGuitar's one offset becomes that of the devices chosen in it, unless they have one of their own by now;
	// it waits while they are not known, until others are chosen (forgetOld)
	void adopt(Optional<TGAudioDevices> chosen) {
		if (chosen.isPresent() && read(TGAudioConfig.read(this.context), KEY).isPresent()) {
			TGAudioConfig.keep(this.context, config -> adopt(config, key(chosen.get())));
		}
	}

	// none (0) was never set
	private static void adopt(TGConfigManager config, String key) {
		int old = config.getIntegerValue(KEY);
		if (old != 0 && !read(config, key).isPresent()) {
			config.setValue(key, old);
		}
		forgetOld(config);
	}

	// an older TuxGuitar's one offset is no other devices'
	static void forgetOld(TGConfigManager config) {
		config.remove(KEY);
	}
}
