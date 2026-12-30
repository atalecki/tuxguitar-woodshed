package app.tuxguitar.audio;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A combination of audio devices: a host API and the input and output device on it, by name ("" for no input device).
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

	// what a setting of the combination is kept under: a device's name may hold any character, a separator's too
	String toKey() {
		return Stream.of(this.hostApi, this.input, this.output).map(name -> name.replace("%", "%25").replace("/", "%2F")).collect(Collectors.joining("/"));
	}
}
