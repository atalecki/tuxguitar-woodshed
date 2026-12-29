package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.device.TGAudioBackend;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The recording offset kept per combination of audio devices, and which combination the audio settings choose.
 */
class TestRecordingOffsets {

	private static final String OLD = "audio.recording-offset";
	private static final TGAudioDevices INTERFACE = new TGAudioDevices("ASIO", "Interface", "Interface");

	private final TGContext context = new TGContext();
	private final TGRecordingOffsets offsets = new TGRecordingOffsets(this.context);
	private final TGAudioBackend backend = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(0, 1,
		new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100),
		new TGAudioDeviceInfo(1, "Speakers", "MME", 0, 2, 44100),
		new TGAudioDeviceInfo(2, "Speakers", "WASAPI", 0, 2, 48000));

	TestRecordingOffsets() {
		KeptSettings.install(this.context);
	}

	private TGConfigManager config() {
		return TGAudioConfig.read(this.context);
	}

	private void keepOld(int samples) {
		TGConfigManager config = this.config();
		config.setValue(OLD, samples);
		config.save();
	}

	// "<the devices' offset> <the one offset of an older TuxGuitar still kept>"
	private String kept(TGAudioDevices devices) {
		return this.offsets.get(devices) + " " + this.config().getStringValue(OLD);
	}

	private static String named(String hostApi, String input, String output) {
		return new TGAudioSettings(hostApi, input, output, 2).getNamedDevices().map(devices -> devices.getHostApi() + ": " + devices.getInput() + " > " + devices.getOutput()).orElse("none");
	}

	private String chosen(String hostApi) {
		return new TGAudioSettings(hostApi, "", "", 2).chooseDevices(this.backend).map(devices -> devices.getHostApi() + ": " + devices.getInput() + " > " + devices.getOutput()).orElse("none");
	}

	// an offset of 0 that was set is one, unlike none
	@Test
	void devicesHaveNoOffsetUntilOneIsSet() {
		OptionalInt before = this.offsets.get(INTERFACE);
		this.offsets.set(INTERFACE, 0);
		assertEquals("OptionalInt.empty OptionalInt[0]", before + " " + this.offsets.get(new TGAudioDevices("ASIO", "Interface", "Interface")));
	}

	// names with the characters settings files and the keys separate with
	@Test
	void devicesAreToldApartWhateverTheirNamesHold() {
		this.offsets.set(new TGAudioDevices("WASAPI", "a/b", "c = 1: d\u00e9"), 5);
		this.offsets.set(new TGAudioDevices("WASAPI", "a", "b/c = 1: d\u00e9"), 6);
		assertEquals("OptionalInt[5] OptionalInt[6]", this.offsets.get(new TGAudioDevices("WASAPI", "a/b", "c = 1: d\u00e9")) + " " + this.offsets.get(new TGAudioDevices("WASAPI", "a", "b/c = 1: d\u00e9")));
	}

	@Test
	void settingOneLeavesTheModulesOtherSettings() {
		TGConfigManager config = this.config();
		config.setValue("audio.input", "Mic");
		config.save();
		this.offsets.set(INTERFACE, 7);
		assertEquals("Mic", this.config().getStringValue("audio.input"));
	}

	@Test
	void anOlderTuxGuitarsOffsetGoesToTheDevicesOnce() {
		this.keepOld(100);
		this.offsets.adopt(Optional.of(INTERFACE));
		this.offsets.adopt(Optional.of(new TGAudioDevices("ASIO", "Pedal", "Pedal")));
		assertEquals("OptionalInt[100] null OptionalInt.empty", this.kept(INTERFACE) + " " + this.offsets.get(new TGAudioDevices("ASIO", "Pedal", "Pedal")));
	}

	@Test
	void itWaitsWhileTheDevicesAreNotKnown() {
		this.keepOld(100);
		this.offsets.adopt(Optional.empty());
		assertEquals("OptionalInt.empty 100", this.kept(INTERFACE));
	}

	// 0 was what it kept when nobody had set one
	@Test
	void anOlderOffsetOfNoneSetsNone() {
		assertEquals("OptionalInt.empty null", this.adopted(0));
	}

	private String adopted(int old) {
		this.keepOld(old);
		this.offsets.adopt(Optional.of(INTERFACE));
		return this.kept(INTERFACE);
	}

	// set or found since, while the older one waited
	@Test
	void anOlderOffsetDoesNotReplaceTheDevicesOwn() {
		this.offsets.set(INTERFACE, 50);
		assertEquals("OptionalInt[50] null", this.adopted(100));
	}

	private void keepSettings(String hostApi, String input, String output, int inputChannels) {
		TGConfigManager config = this.config();
		new TGAudioSettings(hostApi, input, output, inputChannels).write(config);
		config.save();
	}

	// it was that of the devices chosen before, never of those chosen since
	@Test
	void anOlderOffsetWaitsUntilOtherDevicesAreChosen() {
		this.keepSettings("ASIO", "", "", 2);
		this.keepOld(100);
		this.keepSettings("ASIO", "", "", 4);
		String same = this.config().getStringValue(OLD);
		List<String> others = new ArrayList<String>();
		for (String[] other : new String[][] {{"MME", "", ""}, {"ASIO", "Pedal", ""}, {"ASIO", "", "Pedal"}}) {
			this.keepSettings("ASIO", "", "", 2);
			this.keepOld(100);
			this.keepSettings(other[0], other[1], other[2], 2);
			others.add(this.config().getStringValue(OLD));
		}
		assertEquals("100 [null, null, null]", same + " " + others);
	}

	// the output named is unplugged: the host API's default one stands in for it, but the offset is not that one's
	@Test
	void anOlderOffsetDoesNotGoToDevicesStandingInForThoseNamed() {
		String speakers = this.adoptedAsTheAppStarts("Interface");
		assertEquals("OptionalInt.empty 100 | OptionalInt[100] null", speakers + " | " + this.adoptedAsTheAppStarts("Speakers"));
	}

	private String adoptedAsTheAppStarts(String output) {
		this.keepSettings("MME", "", output, 2);
		this.keepOld(100);
		TGLiveAudio audio = TGLiveAudio.getInstance(this.context);
		audio.use(this.backend);
		audio.openKept();
		audio.close();
		return this.kept(new TGAudioDevices("MME", "Mic", "Speakers"));
	}

	// known by name even while unplugged; ASIO opens one device for both, so one name is enough
	@Test
	void theDevicesNamedAreThoseChosenUnlessADefaultIsLeft() {
		assertEquals("WASAPI: Mic > Speakers | none | none | none | ASIO: Pedal > Pedal | ASIO: Pedal > Pedal | none", String.join(" | ", named("WASAPI", "Mic", "Speakers"), named("WASAPI", "Mic", ""),
			named("WASAPI", "", "Speakers"), named("", "Mic", "Speakers"), named("ASIO", "Pedal", ""), named("ASIO", "", "Pedal"), named("ASIO", "", "")));
	}

	// the first the backend lists
	@Test
	void aDeviceMayBeTheFirstListed() {
		TGAudioBackend first = new TestBackend(TestLiveDevice.RAMPS, 0, 0).list(0, 0, new TGAudioDeviceInfo(0, "Interface", "ASIO", 2, 2, 44100));
		assertEquals("Interface", new TGAudioSettings("ASIO", "", "", 2).chooseDevices(first).map(TGAudioDevices::getOutput).orElse("none"));
	}

	// the backend's defaults; a host API without an input; one without devices
	@Test
	void defaultsAreTheDevicesTheyAre() {
		assertEquals("MME: Mic > Speakers | WASAPI:  > Speakers | none", this.chosen("") + " | " + this.chosen("WASAPI") + " | " + this.chosen("ASIO"));
	}
}
