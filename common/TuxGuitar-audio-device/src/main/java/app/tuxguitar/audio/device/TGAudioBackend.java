package app.tuxguitar.audio.device;

import java.util.List;

/**
 * The native audio library TuxGuitar plays and records through: its host APIs, the devices they list, and streams on
 * them. A stream opens input channels 1 to inputChannels of the input device (none: no input) and the first
 * outputChannels of the output device, at the sample rate (0: the output device's own), and runs its callback in
 * blocks of frames.
 */
public interface TGAudioBackend {

	// none: no input device, no default device
	int NONE = -1;

	// looks for the devices connected now, which it lists from then on, at other indexes maybe: every stream must be closed
	// first, and it runs on the thread the backend was loaded on. Failing, it lists none until it looks again
	void refresh() throws TGAudioDeviceException;

	List<String> getHostApis();

	List<TGAudioDeviceInfo> getDevices();

	int getDefaultInput();

	int getDefaultOutput();

	// the host API's own default devices; none without such a device, or without such a host API
	int getDefaultInput(String hostApi);

	int getDefaultOutput(String hostApi);

	TGAudioStream open(int inputDevice, int inputChannels, int outputDevice, int outputChannels, double sampleRate, int frames, TGAudioCallback callback) throws TGAudioDeviceException;
}
