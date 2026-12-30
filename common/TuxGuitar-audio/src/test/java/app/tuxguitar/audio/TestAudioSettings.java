package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.device.TGAudioBackend;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;
import app.tuxguitar.util.properties.TGPropertiesManager;

/**
 * TuxGuitar's choice of audio devices: kept in its configuration, and chosen on the backend's devices. The backend lists
 * a microphone and speakers on MME (the defaults), the speakers on WASAPI too, an 8-channel interface on ASIO and a mono headset on MME.
 */
class TestAudioSettings {

	private final TGContext context = new TGContext();
	private final TGAudioBackend backend = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(0, 1,
		new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100),
		new TGAudioDeviceInfo(1, "Speakers", "MME", 0, 2, 44100),
		new TGAudioDeviceInfo(2, "Speakers", "WASAPI", 0, 2, 48000),
		new TGAudioDeviceInfo(3, "Interface", "ASIO", 8, 8, 48000),
		new TGAudioDeviceInfo(4, "Headset", "MME", 1, 1, 44100));

	TestAudioSettings() {
		TGPropertiesManager.getInstance(this.context).setPropertiesFactory(MapProperties::new);
	}

	private TGConfigManager config() {
		return new TGConfigManager(this.context, "tuxguitar-audio");
	}

	private static String describe(TGAudioSettings settings) {
		return settings.getHostApi() + "|" + settings.getInput() + "|" + settings.getOutput() + "|" + settings.getInputChannels();
	}

	// "<input device> x<input channels> to <output device>"
	private String chosen(TGAudioSettings settings) {
		return chosen(this.backend, settings);
	}

	private static String chosen(TGAudioBackend backend, TGAudioSettings settings) {
		int input = settings.chooseInput(backend);
		return input + " x" + settings.countInputChannels(backend, input) + " to " + settings.chooseOutput(backend);
	}

	// a microphone and two interfaces, all on the host API; the defaults of the backend are the microphone and the second interface
	private static TGAudioBackend interfaces(String hostApi) {
		return new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(0, 2,
			new TGAudioDeviceInfo(0, "Mic", hostApi, 1, 0, 48000),
			new TGAudioDeviceInfo(1, "First", hostApi, 2, 2, 48000),
			new TGAudioDeviceInfo(2, "Second", hostApi, 2, 2, 48000),
			new TGAudioDeviceInfo(3, "Speakers", hostApi, 0, 2, 48000));
	}

	// "<input>, <output>" named on the host API -> what is chosen on its interfaces
	private static String onInterfaces(String hostApi, String input, String output) {
		return chosen(interfaces(hostApi), new TGAudioSettings(hostApi, input, output, 2));
	}

	@Test
	void nothingChosenYetIsTheDefaultDevicesWithTwoInputChannels() {
		assertEquals("|||2", describe(TGAudioSettings.read(config())));
	}

	@Test
	void theChoiceIsReadBackAsWritten() {
		TGConfigManager config = config();
		new TGAudioSettings("ASIO", "Interface", "Interface", 4).write(config);
		assertEquals("ASIO|Interface|Interface|4", describe(TGAudioSettings.read(config)));
	}

	// none named; or the speakers named as input and the microphone as output, which cannot serve so
	@Test
	void theDefaultDevicesWhenNoneThatServesIsNamed() {
		assertEquals("0 x2 to 1 | 0 x2 to 1", chosen(new TGAudioSettings("", "", "", 2)) + " | " + chosen(new TGAudioSettings("MME", "Speakers", "Mic", 2)));
	}

	// not the backend's default ones, which are another host API's; an input the host API does not have is none
	@Test
	void theDefaultDevicesOfAHostApiAreItsOwn() {
		assertEquals("3 x2 to 3 | -1 x0 to 2 | 3 x2 to 3", chosen(new TGAudioSettings("ASIO", "", "", 2)) + " | " + chosen(new TGAudioSettings("WASAPI", "", "", 2))
			+ " | " + chosen(new TGAudioSettings("ASIO", "Unplugged", "Unplugged", 2)));
	}

	// ASIO's default is its first device, here one without outputs; the speakers of the backend's default are not ASIO's
	@Test
	void aDefaultThatCannotServeIsTheHostApisFirstDeviceThatDoes() {
		TGAudioBackend first = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(TGAudioBackend.NONE, 0,
			new TGAudioDeviceInfo(0, "Speakers", "MME", 0, 2, 44100),
			new TGAudioDeviceInfo(1, "Mic", "ASIO", 1, 0, 48000),
			new TGAudioDeviceInfo(2, "Interface", "ASIO", 2, 2, 48000));
		assertEquals("2 x2 to 2", chosen(first, new TGAudioSettings("ASIO", "", "", 2)));
	}

	// ASIO opens one device for both: the one named, or the default output, is the input too when it has inputs
	@Test
	void onAsioTheSideLeftAtItsDefaultIsTheOtherSidesDevice() {
		assertEquals("2 x2 to 2 | 1 x2 to 1 | 1 x2 to 1", onInterfaces("ASIO", "", "") + " | " + onInterfaces("ASIO", "", "First") + " | " + onInterfaces("ASIO", "First", ""));
	}

	// on other host APIs; and on ASIO with a device that has only inputs, or only outputs (ASIO refuses the two then)
	@Test
	void otherwiseTheSideLeftAtItsDefaultIsTheHostApisDefault() {
		assertEquals("Core Audio 0 x1 to 1 | 1 x2 to 2, ASIO 0 x1 to 2 | 0 x1 to 3", "Core Audio " + onInterfaces("Core Audio", "", "First") + " | " + onInterfaces("Core Audio", "First", "")
			+ ", ASIO " + onInterfaces("ASIO", "Mic", "") + " | " + onInterfaces("ASIO", "", "Speakers"));
	}

	// a mono headset serves with its one channel each way
	@Test
	void aDeviceIsTheOneOfThatNameOnTheHostApiWithAtMostTheChannelsItHas() {
		assertEquals("-1 x0 to 2 | 3 x4 to 3 | 3 x8 to 3 | 4 x1 to 4", chosen(new TGAudioSettings("WASAPI", "", "Speakers", 2))
			+ " | " + chosen(new TGAudioSettings("ASIO", "Interface", "Interface", 4)) + " | " + chosen(new TGAudioSettings("ASIO", "Interface", "Interface", 16))
			+ " | " + chosen(new TGAudioSettings("MME", "Headset", "Headset", 2)));
	}

	// to choose from: the devices of a host API that have inputs, or outputs, in the backend's order
	@Test
	void theDevicesOfAHostApiThatServe() {
		assertEquals("[Mic, Headset] [Speakers, Headset] [Interface]", TGAudioSettings.inputs(this.backend, "MME") + " " + TGAudioSettings.outputs(this.backend, "MME") + " " + TGAudioSettings.outputs(this.backend, "ASIO"));
	}

	// a host API left at its default stands for the one of the default output, else of the default input; without any
	// device there is none
	@Test
	void withoutAHostApiTheDevicesToChooseFromAreThoseOfTheDefaultOne() {
		TGAudioDeviceInfo mic = new TGAudioDeviceInfo(1, "Mic", "ASIO", 1, 0, 48000);
		TestBackend inputOnly = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(1, TGAudioBackend.NONE, new TGAudioDeviceInfo(0, "Speakers", "MME", 0, 2, 44100), mic);
		TestBackend apart = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(1, 0, new TGAudioDeviceInfo(0, "Speakers", "MME", 0, 2, 44100), mic);
		TestBackend nothing = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(TGAudioBackend.NONE, TGAudioBackend.NONE);
		assertEquals("MME [Mic, Headset] [Speakers, Headset] | ASIO [Mic] [] | MME [] [Speakers] |  [] []", listed(this.backend) + " | " + listed(inputOnly) + " | " + listed(apart) + " | " + listed(nothing));
	}

	private static String listed(TGAudioBackend backend) {
		return TGAudioSettings.getDefaultHostApi(backend) + " " + TGAudioSettings.inputs(backend, "") + " " + TGAudioSettings.outputs(backend, "");
	}

	// the input named that is not there to record from; on ASIO the output named is the input too
	@Test
	void theInputNamedIsMissingUnlessTheHostApiListsItWithInputs() {
		assertEquals("null null Spark Speakers Spark null", String.join(" ", missing("", ""), missing("MME", "Mic"), missing("MME", "Spark"), missing("MME", "Speakers"),
			missing(new TGAudioSettings("ASIO", "", "Spark", 2)), missing(new TGAudioSettings("MME", "", "Spark", 2))));
	}

	private String missing(String hostApi, String input) {
		return missing(new TGAudioSettings(hostApi, input, "", 2));
	}

	private String missing(TGAudioSettings settings) {
		return String.valueOf(settings.findMissingInput(this.backend).orElse(null));
	}

	@Test
	void noInputDeviceOpensNoInputChannel() {
		TGAudioBackend none = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(TGAudioBackend.NONE, 0, new TGAudioDeviceInfo(0, "Speakers", "MME", 0, 2, 44100));
		TGAudioSettings settings = new TGAudioSettings("", "", "", 2);
		assertEquals(TGAudioBackend.NONE + " 0", settings.chooseInput(none) + " " + settings.countInputChannels(none, settings.chooseInput(none)));
	}

	// a default output just past the devices there are
	@Test
	void aDefaultOutputThatIsNoDeviceMakesNoCombination() {
		TestBackend backend = new TestBackend(new SilentDevice(), 0, 0).list(0, 1, new TGAudioDeviceInfo(0, "Interface", "ASIO", 2, 2, 44100));
		assertFalse(new TGAudioSettings("", "", "", 2).chooseDevices(backend).isPresent());
	}
}
