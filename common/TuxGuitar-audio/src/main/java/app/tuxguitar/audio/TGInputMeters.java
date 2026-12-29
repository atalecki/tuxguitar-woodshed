package app.tuxguitar.audio;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.song.models.TGAudioInput;

/**
 * The level of each input channel of the audio device, whether or not a track records from it, so I can see which one my
 * instrument is on. A live device feeds them each block until closed; any other leaves them silent.
 */
public final class TGInputMeters implements TGLiveDevice.Listener, AutoCloseable {

	private final TGAudioDevice device;
	// input channel 1 first
	private final List<TGInputLevel> levels;

	private TGInputMeters(TGAudioDevice device) {
		this.device = device;
		this.levels = IntStream.range(0, device.getInputChannels()).mapToObj(channel -> new TGInputLevel()).collect(Collectors.toList());
	}

	// until closed
	public static TGInputMeters listen(TGAudioDevice device) {
		TGInputMeters meters = new TGInputMeters(device);
		if (device instanceof TGLiveDevice) {
			((TGLiveDevice) device).addListener(meters);
		}
		return meters;
	}

	public List<TGInputLevel> getLevels() {
		return this.levels;
	}

	// on the device's thread
	public void played(long clock, int frames) {
		IntStream.range(0, this.levels.size()).forEach(index -> this.levels.get(index).deliver(this.device.capture(TGAudioInput.mono(index + 1), clock, frames)));
	}

	public void close() {
		if (this.device instanceof TGLiveDevice) {
			((TGLiveDevice) this.device).removeListener(this);
		}
	}
}
