package app.tuxguitar.audio;

import java.util.Objects;

/**
 * A combination of audio devices: a host API and the input and output device on it, by name ("" for no input device).
 * Equal by value.
 */
public final class TGAudioDevices {

	private final String hostApi;
	private final String input;
	private final String output;

	public TGAudioDevices(String hostApi, String input, String output) {
		this.hostApi = hostApi;
		this.input = input;
		this.output = output;
	}

	public String getHostApi() {
		return this.hostApi;
	}

	public String getInput() {
		return this.input;
	}

	public String getOutput() {
		return this.output;
	}

	public boolean equals(Object other) {
		return other instanceof TGAudioDevices && this.toString().equals(other.toString());
	}

	public int hashCode() {
		return Objects.hash(this.hostApi, this.input, this.output);
	}

	// one line each, as no device's name holds a line break
	public String toString() {
		return this.hostApi + "\n" + this.input + "\n" + this.output;
	}
}
