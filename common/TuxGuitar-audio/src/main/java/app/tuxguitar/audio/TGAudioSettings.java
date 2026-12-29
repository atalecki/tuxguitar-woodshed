package app.tuxguitar.audio;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.tuxguitar.audio.device.TGAudioBackend;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * TuxGuitar's choice of audio devices, kept in its configuration: the host API, the input and the output device by name
 * (none named: the host API's default ones, the backend's when no host API is named), and how many input channels to open
 * from channel 1. The recording offset of the devices chosen is kept apart (TGRecordingOffsets).
 */
public final class TGAudioSettings {

	public static final String HOST_API = "audio.host-api";
	public static final String INPUT = "audio.input";
	public static final String OUTPUT = "audio.output";
	public static final String INPUT_CHANNELS = "audio.input-channels";

	// the host API that opens one device for input and output both
	private static final String ONE_DEVICE = "ASIO";
	private static final int DEFAULT_INPUT_CHANNELS = 2;
	private static final Predicate<TGAudioDeviceInfo> INPUTS = device -> device.getInputs() > 0;
	private static final Predicate<TGAudioDeviceInfo> OUTPUTS = device -> device.getOutputs() > 0;

	private final String hostApi;
	private final String input;
	private final String output;
	private final int inputChannels;

	public TGAudioSettings(String hostApi, String input, String output, int inputChannels) {
		this.hostApi = hostApi;
		this.input = input;
		this.output = output;
		this.inputChannels = inputChannels;
	}

	public static TGAudioSettings read(TGConfigManager config) {
		return new TGAudioSettings(config.getStringValue(HOST_API, ""), config.getStringValue(INPUT, ""), config.getStringValue(OUTPUT, ""),
			config.getIntegerValue(INPUT_CHANNELS, DEFAULT_INPUT_CHANNELS));
	}

	// other devices than those kept so far do not get their recording offset of an older TuxGuitar
	public void write(TGConfigManager config) {
		if (!this.choosesDevicesOf(read(config))) {
			TGRecordingOffsets.forgetOld(config);
		}
		config.setValue(HOST_API, this.hostApi);
		config.setValue(INPUT, this.input);
		config.setValue(OUTPUT, this.output);
		config.setValue(INPUT_CHANNELS, this.inputChannels);
	}

	private boolean choosesDevicesOf(TGAudioSettings other) {
		return this.hostApi.equals(other.hostApi) && this.input.equals(other.input) && this.output.equals(other.output);
	}

	// the same devices, with as many input channels
	boolean isSameAs(TGAudioSettings other) {
		return this.choosesDevicesOf(other) && this.inputChannels == other.inputChannels;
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

	public int getInputChannels() {
		return this.inputChannels;
	}

	// the combination chosen on the backend, each default the device it is; none without an output device
	Optional<TGAudioDevices> chooseDevices(TGAudioBackend backend) {
		int input = this.chooseInput(backend);
		int output = this.chooseOutput(backend);
		if (output < 0 || output >= backend.getDevices().size()) {
			return Optional.empty();
		}
		TGAudioDeviceInfo device = backend.getDevices().get(output);
		return Optional.of(new TGAudioDevices(device.getHostApi(), (input == TGAudioBackend.NONE ? "" : backend.getDevices().get(input).getName()), device.getName()));
	}

	// the input chosen by name when the backend does not list it to record from: a default one stands in for it, if any
	Optional<String> findMissingInput(TGAudioBackend backend) {
		return Optional.of(this.nameInput()).filter(name -> !name.isEmpty() && !this.find(backend, INPUTS, device -> device.getName().equals(name)).isPresent());
	}

	// on ASIO the output named is the input too
	private String nameInput() {
		return (this.isOneDevice() && this.input.isEmpty() ? this.output : this.input);
	}

	// the combination chosen by name, whether or not it is there now (on ASIO one name is both); none with a default
	Optional<TGAudioDevices> getNamedDevices() {
		String input = this.nameInput();
		String output = (this.isOneDevice() && this.output.isEmpty() ? this.input : this.output);
		return (this.hostApi.isEmpty() || input.isEmpty() || output.isEmpty() ? Optional.empty() : Optional.of(new TGAudioDevices(this.hostApi, input, output)));
	}

	// whether they are the devices named, none standing in for one that is not there (a default is whichever it is)
	boolean areThoseNamed(TGAudioDevices devices) {
		return (this.input.isEmpty() || this.input.equals(devices.getInput())) && (this.output.isEmpty() || this.output.equals(devices.getOutput()));
	}

	// the output device: the one of that name on the host API that has outputs, else on ASIO the input device named if it
	// has outputs, else the default output
	public int chooseOutput(TGAudioBackend backend) {
		return this.find(backend, OUTPUTS, device -> device.getName().equals(this.output))
			.or(() -> this.find(backend, OUTPUTS, device -> this.isOneDevice() && device.getName().equals(this.input)))
			.orElseGet(() -> this.hostApi.isEmpty() ? backend.getDefaultOutput() : this.ownDefault(backend, OUTPUTS, backend.getDefaultOutput(this.hostApi)));
	}

	// the input device: the one of that name on the host API that has inputs, else on ASIO the output device chosen if it
	// has inputs, else the default input
	public int chooseInput(TGAudioBackend backend) {
		int output = this.chooseOutput(backend);
		return this.find(backend, INPUTS, device -> device.getName().equals(this.input))
			.or(() -> this.find(backend, INPUTS, device -> this.isOneDevice() && device.getIndex() == output))
			.orElseGet(() -> this.hostApi.isEmpty() ? backend.getDefaultInput() : this.ownDefault(backend, INPUTS, backend.getDefaultInput(this.hostApi)));
	}

	// the host API's default device, else (ASIO names its first device, even one that cannot serve) its first that serves
	private int ownDefault(TGAudioBackend backend, Predicate<TGAudioDeviceInfo> serves, int preferred) {
		return this.find(backend, serves, device -> device.getIndex() == preferred).or(() -> this.find(backend, serves, device -> true)).orElse(TGAudioBackend.NONE);
	}

	private boolean isOneDevice() {
		return this.hostApi.equals(ONE_DEVICE);
	}

	private Optional<Integer> find(TGAudioBackend backend, Predicate<TGAudioDeviceInfo> serves, Predicate<TGAudioDeviceInfo> wanted) {
		return serving(backend, this.hostApi, serves).filter(wanted).map(TGAudioDeviceInfo::getIndex).findFirst();
	}

	// the host API that one left at its default ("") stands for: the default output's, else the default input's; "" without
	public static String getDefaultHostApi(TGAudioBackend backend) {
		return IntStream.of(backend.getDefaultOutput(), backend.getDefaultInput()).filter(index -> index >= 0 && index < backend.getDevices().size())
			.mapToObj(index -> backend.getDevices().get(index).getHostApi()).findFirst().orElse("");
	}

	// the devices of the host API (of the default one for "") that have inputs, in the backend's order
	public static List<String> inputs(TGAudioBackend backend, String hostApi) {
		return serving(backend, hostApi, INPUTS).map(TGAudioDeviceInfo::getName).collect(Collectors.toList());
	}

	// the devices of the host API (of the default one for "") that have outputs, in the backend's order
	public static List<String> outputs(TGAudioBackend backend, String hostApi) {
		return serving(backend, hostApi, OUTPUTS).map(TGAudioDeviceInfo::getName).collect(Collectors.toList());
	}

	private static Stream<TGAudioDeviceInfo> serving(TGAudioBackend backend, String hostApi, Predicate<TGAudioDeviceInfo> serves) {
		String listed = (hostApi.isEmpty() ? getDefaultHostApi(backend) : hostApi);
		return backend.getDevices().stream().filter(device -> device.getHostApi().equals(listed) && serves.test(device));
	}

	// the input channels to open on the input device: as many as chosen, at most as many as it has; none without one
	public int countInputChannels(TGAudioBackend backend, int input) {
		return (input == TGAudioBackend.NONE ? 0 : Math.min(this.inputChannels, backend.getDevices().get(input).getInputs()));
	}
}
