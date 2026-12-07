package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.audio.scoring.DetectorTestSite;
import app.tuxguitar.audio.scoring.TGComputer;
import app.tuxguitar.audio.scoring.TGDetectorClassLoading;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.scoring.TGDetectorInstall;
import app.tuxguitar.audio.scoring.TGDetectorOffer;
import app.tuxguitar.audio.scoring.TGDownloadWatch;
import app.tuxguitar.audio.scoring.TGScoringPreset;
import app.tuxguitar.audio.scoring.TGScoringSettings;
import app.tuxguitar.util.configuration.TGConfigManager;
import app.tuxguitar.audio.scoring.TGDetectorPins;
import app.tuxguitar.audio.scoring.TGDetectorState;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import io.cucumber.java.After;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps of the note detector's install: the test site (the README's) as the download site, the note detector's folder
 * a scenario's own, the offer to download it answered as the scenario says (and what was so when it was asked), turning
 * on scoring my takes, and what the site was asked.
 */
public class DetectorSteps {

	private final AudioWorld world;
	private DetectorTestSite site;
	private TGDetectorInstall install;
	private Path folder;
	// each offer made: its text
	private final List<String> offers = new ArrayList<String>();
	// when the offer was made: whether scoring was on, and how many requests the site had had
	private final List<String> whenOffered = new ArrayList<String>();
	private boolean accept;
	private boolean cancelHalfway;
	private TGConfigManager config;
	// each time the download said how far it had got
	private final List<String> told = new ArrayList<String>();

	public DetectorSteps(AudioWorld world) {
		this.world = world;
	}

	private TGTakeScoring scoring() {
		return TGTakeScoring.getInstance(world.fixture().context);
	}

	// TuxGuitar's detector code, as the detector module's build makes it (a folder of classes)
	static Path code() {
		return java.nio.file.Paths.get(System.getProperty("tg.detector.code", "../TuxGuitar-audio-detector-basicpitch/target/classes"));
	}

	@Given("the detector download site is the test site")
	public void theTestSite() throws IOException {
		site = new DetectorTestSite(TGDetectorPins.PRODUCTION);
		folder = Files.createTempDirectory("tuxguitar-").resolve("note-detector");
		use(new TGDetectorInstall(site.getPins(), folder, new TGDetectorClassLoading(code())));
		scoring().setComputer(new TGComputer("Windows 11", "amd64"));
		scoring().setOffer(new TGDetectorOffer() {
			public boolean accept(String offer) {
				offers.add(offer);
				whenOffered.add((scoring().isOn() ? "on" : "off") + ", " + site.getRequests().size() + " requests");
				return accept;
			}

			public TGDownloadWatch watch() {
				return (bytes, total) -> {
					told.add(TGDownloadWatch.reading(bytes, total));
					return (!cancelHalfway || bytes < total / 2);
				};
			}
		});
		scoring().setRemembered(settings -> settings.write(config()));
	}

	// TuxGuitar's settings of the audio module (one for the scenario: they are kept in a map)
	private TGConfigManager config() {
		if (config == null) {
			config = new TGConfigManager(world.fixture().context, "tuxguitar-audio");
		}
		return config;
	}

	// the real note detector (@detector): installed in the cache, filled once from the pinned addresses (a file that cannot
	// be fetched or differs from its pin fails), and its code as the detector module's build makes it
	@Given("the note detector is installed from the pinned files")
	public void installedFromThePinnedFiles() throws TGScoringRefusal {
		assertTrue(Files.isDirectory(code()), "build the detector code first: mvn -f common/TuxGuitar-audio-detector-basicpitch/pom.xml package (" + code() + ")");
		TGDetectorInstall cache = new TGDetectorInstall(TGDetectorPins.PRODUCTION, cache(), new TGDetectorClassLoading(code()));
		if (cache.state() != TGDetectorState.INSTALLED) {
			cache.install();
		}
		use(cache);
		detectorIs(TGDetectorState.INSTALLED);
	}

	// the cache of the real pinned files (git-ignored)
	static Path cache() {
		return java.nio.file.Paths.get(System.getProperty("tg.detector.cache", "../TuxGuitar-audio-detector-basicpitch/detector-cache"));
	}

	TGDetectorInstall install() {
		return this.install;
	}

	// no note detector given (the Test Detector taken back) and none installed: the download site is the test site, its
	// folder empty
	@Given("no note detector is installed")
	public void notInstalled() throws IOException {
		scoring().setDetector(null);
		theTestSite();
		detectorIs(TGDetectorState.NOT_INSTALLED);
	}

	@Given("this computer is a Mac with an Intel processor")
	public void anIntelMac() {
		scoring().setComputer(new TGComputer("Mac OS X", "x86_64"));
	}

	void use(TGDetectorInstall install) {
		this.install = install;
		scoring().setInstall(install);
	}

	@After
	public void closeTheSite() throws IOException {
		if (site != null) {
			site.close();
			remove(folder.getParent());
		}
	}

	private static void remove(Path folder) throws IOException {
		try (Stream<Path> paths = Files.walk(folder)) {
			paths.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(java.io.File::delete);
		}
	}

	@ParameterType("installed|not installed|damaged")
	public TGDetectorState detectorState(String text) {
		return TGDetectorState.valueOf(text.replace(' ', '_').toUpperCase(java.util.Locale.ROOT));
	}

	// a Given checks it too
	@Then("the note detector is {detectorState}")
	public void detectorIs(TGDetectorState state) {
		assertEquals(state, install.state());
	}

	// installed from the site, which then has been asked for nothing yet
	@Given("the note detector has been installed")
	public void haveInstalled() throws TGScoringRefusal {
		install.install();
		detectorIs(TGDetectorState.INSTALLED);
		site.forgetRequests();
	}

	@Given("I will {word} the download of the note detector")
	public void willAnswer(String answer) {
		accept = answer.equals("accept");
	}

	@Given("I will accept the download of the note detector and cancel it halfway")
	public void willCancelHalfway() {
		accept = true;
		cancelHalfway = true;
	}

	@Then("the download said how far it had got, from {string} to {string}, never going back")
	public void toldHowFar(String first, String last) {
		assertEquals(first + " | " + last, told.get(0) + " | " + told.get(told.size() - 1));
		List<Double> got = told.stream().map(reading -> Double.valueOf(reading.split(" ")[0])).collect(Collectors.toList());
		assertEquals(got.stream().sorted().collect(Collectors.toList()), got);
	}

	// loaded from what is installed (the test site's stand-ins do not make a detector: that is refused)
	@Given("TuxGuitar has loaded the note detector's files")
	public void haveLoaded() {
		try {
			install.load();
		} catch (TGScoringRefusal notADetector) {
			// the runtime jar stays loaded all the same
		}
	}

	@When("I turn off scoring my takes")
	public void turnOff() {
		scoring().turnOff();
	}

	@Given("TuxGuitar's settings remember scoring my takes {word}, {word}")
	public void remember(String on, String preset) {
		new TGScoringSettings(on.equals("on"), TGScoringPreset.valueOf(preset.toUpperCase(java.util.Locale.ROOT))).write(config());
	}

	@Given("TuxGuitar's settings hold nothing about scoring")
	public void rememberNothing() {
		config().remove(TGScoringSettings.ON);
		config().remove(TGScoringSettings.PRESET);
	}

	@Then("TuxGuitar's settings now remember scoring my takes {word}, {word}")
	public void nowRemember(String on, String preset) {
		TGScoringSettings settings = TGScoringSettings.read(config());
		assertEquals(on + ", " + preset, (settings.isOn() ? "on" : "off") + ", " + settings.getPreset().getName());
	}

	@When("TuxGuitar starts")
	public void starts() {
		TGScoringQueue.getInstance(world.fixture().context).start(TGScoringSettings.read(config()), () -> {
		});
	}

	@Then("the scoring preset is {word}")
	public void presetIs(String preset) {
		TGScoringPreset now = scoring().getPreset();
		assertEquals(preset, now.getName());
	}

	@When("I turn on scoring my takes")
	public void turnOn() {
		world.setRefusal(null);
		try {
			scoring().turnOn();
		} catch (TGScoringRefusal refused) {
			world.setRefusal(refused.getMessage());
		}
	}

	@Given("I have turned on scoring my takes, accepting the download, and been told {string}")
	public void haveTurnedOnAndBeenTold(String told) {
		accept = true;
		turnOn();
		iAmTold(told);
	}

	@Then("I am told {string}")
	public void iAmTold(String told) {
		assertEquals(told, world.refusal());
	}

	// the offers made, joined by " | " (none: "")
	@Then("TuxGuitar offers to download the note detector, saying {string}")
	public void offers(String offer) {
		assertEquals(offer, String.join(" | ", offers));
	}

	@Then("TuxGuitar did not offer to download the note detector")
	public void didNotOffer() {
		offers("");
	}

	@Then("scoring my takes is off until I answer")
	public void offUntilIAnswer() {
		assertTrue(whenOffered.get(0).startsWith("off, "), whenOffered.toString());
	}

	@Then("the test site was asked for nothing until I answered")
	public void askedNothingUntilIAnswered() {
		assertTrue(whenOffered.get(0).endsWith(", 0 requests"), whenOffered.toString());
	}

	@Then("the test site was asked for nothing")
	public void askedNothing() {
		assertEquals(new ArrayList<DetectorTestSite.Request>(), site.getRequests());
	}

	@Then("the note detector's folder holds nothing")
	public void folderHoldsNothing() throws IOException {
		try (Stream<Path> held = (Files.exists(folder) ? Files.list(folder) : Stream.empty())) {
			assertEquals(new ArrayList<Path>(), held.collect(Collectors.toList()));
		}
	}

	@Given("the test site serves the model with one byte changed")
	public void changeAByte() {
		site.changeAByteOfTheModel();
	}

	@Given("the test site serves the runtime cut short")
	public void cutShort() {
		site.cutTheRuntimeShort();
	}

	@Given("the test site cannot be reached")
	public void unreachable() {
		site.close();
	}

	@Given("the test site serves the pinned files as they are")
	public void asPinned() {
		site.serveAsPinned();
	}

	@Given("one byte of its model file has changed")
	public void modelChanged() throws IOException {
		Path model = folder.resolve(install.getPins().getModel().getName());
		byte[] bytes = Files.readAllBytes(model);
		bytes[bytes.length / 3] ^= 1;
		Files.write(model, bytes);
	}

	@Given("the song is named {string}")
	public void theSongIsNamed(String name) {
		world.song().setName(name);
	}

	@Then("the test site was asked only for the pinned ONNX Runtime and Basic Pitch files")
	public void askedOnlyForThePinnedFiles() {
		List<String> pinned = install.getPins().files().stream().map(file -> "GET " + file.getUrl().getPath()).collect(Collectors.toList());
		assertEquals(pinned, site.getRequests().stream().map(request -> request.method + " " + request.path).collect(Collectors.toList()));
	}

	// no request carried a cookie, credentials or where it came from, said who I am or what I play, or asked a query;
	// each says only that it is TuxGuitar
	@Then("no request carried my user name, my song or a cookie")
	public void nothingAboutMe() {
		List<String> mine = Arrays.asList(System.getProperty("user.name"), world.song().getName());
		for (DetectorTestSite.Request request : site.getRequests()) {
			assertFalse(request.headers.keySet().stream().anyMatch(Arrays.asList("cookie", "cookie2", "authorization", "referer", "from")::contains), request.headers.toString());
			assertEquals(List.of("TuxGuitar"), request.headers.get("user-agent"));
			assertFalse(request.path.contains("?"), request.path);
			assertFalse(mine.stream().anyMatch(mentionedIn(request)), request.path + " " + request.headers);
		}
	}

	private static Predicate<String> mentionedIn(DetectorTestSite.Request request) {
		String said = (request.path + " " + request.headers).toLowerCase(java.util.Locale.ROOT);
		return text -> said.contains(text.toLowerCase(java.util.Locale.ROOT));
	}
}
