package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import app.tuxguitar.audio.KeptSettings;
import app.tuxguitar.audio.TGAudioSettings;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.audio.TestBackend;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.util.configuration.TGConfigManager;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps on the recording offset of each combination of audio devices, on the app's live audio (TGLiveAudio) with a
 * double of the native backend, its settings kept as the app keeps them (KeptSettings).
 */
public class OffsetSteps {

	private static final int INPUT_CHANNELS = 2;

	private final AudioWorld world;
	private TestBackend backend;

	public OffsetSteps(AudioWorld world) {
		this.world = world;
	}

	@Before("@calibration")
	public void keepSettings() {
		KeptSettings.install(world.fixture().context);
	}

	private TGLiveAudio audio() {
		return TGLiveAudio.getInstance(world.fixture().context);
	}

	private TGConfigManager config() {
		return new TGConfigManager(world.fixture().context, TGLiveAudio.MODULE);
	}

	@Given("the audio devices are:")
	public void theAudioDevicesAre(List<Map<String, String>> devices) {
		backend = new TestBackend(world.device(), 0, 0).list(0, 0, IntStream.range(0, devices.size()).mapToObj(index -> device(index, devices.get(index))).toArray(TGAudioDeviceInfo[]::new));
		audio().use(backend);
	}

	private static TGAudioDeviceInfo device(int index, Map<String, String> device) {
		return new TGAudioDeviceInfo(index, device.get("device"), device.get("host API"), Integer.parseInt(device.get("inputs")), Integer.parseInt(device.get("outputs")), TestInterface.SAMPLE_RATE);
	}

	@Given("the default input and output of {string} are {string}")
	public void theDefaultsAre(String hostApi, String device) {
		backend.setDefaults(hostApi, device);
	}

	// as the audio settings keep and open them
	@Given("I have chosen the input {string} and the output {string} of {string}")
	@When("I choose the input {string} and the output {string} of {string}")
	public void choose(String input, String output, String hostApi) {
		TGAudioSettings settings = settings(input, output, hostApi);
		keep(settings);
		audio().open(settings);
	}

	@When("I choose the default input and the default output of {string}")
	public void chooseTheDefaults(String hostApi) {
		choose("", "", hostApi);
	}

	private static TGAudioSettings settings(String input, String output, String hostApi) {
		return new TGAudioSettings(hostApi, input, output, INPUT_CHANNELS);
	}

	private void keep(TGAudioSettings settings) {
		TGConfigManager config = config();
		settings.write(config);
		config.save();
	}

	// as TuxGuitar before calibration kept them: one offset, whatever the devices
	@Given("an older TuxGuitar kept the input {string} and the output {string} of {string} and a recording offset of {int} samples")
	public void anOlderTuxGuitarKept(String input, String output, String hostApi, int samples) {
		TGConfigManager config = config();
		config.clear();
		settings(input, output, hostApi).write(config);
		config.setValue("audio.recording-offset", samples);
		config.save();
	}

	// what it kept is all it has: its audio closed, the offset in use gone
	@When("I start TuxGuitar again")
	public void startAgain() {
		audio().close();
		world.session().setRecordingOffset(0);
		audio().openKept();
	}

	@Then("the recording offset is {int} samples")
	public void theRecordingOffsetIs(int samples) {
		assertEquals(samples, world.session().getRecordingOffset());
	}

	@Then("the recording offset of the input {string} and the output {string} of {string} is {int} samples")
	public void theRecordingOffsetOf(String input, String output, String hostApi, int samples) {
		assertEquals(samples, audio().getRecordingOffset(settings(input, output, hostApi)));
	}
}
