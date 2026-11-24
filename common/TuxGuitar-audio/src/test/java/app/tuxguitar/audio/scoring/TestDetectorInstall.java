package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.TuxGuitarMessages;

/**
 * The note detector's install: the pinned files and their check, its state, downloading and installing them from the
 * test site (small stand-ins here: a runtime of 3000 bytes and a model of 1000), what a download asks for, a download
 * that fails, and loading.
 */
public class TestDetectorInstall {

	{
		TuxGuitarMessages.speak(Map.of());
	}

	private static String times(String text, int count) {
		return String.join("", java.util.Collections.nCopies(count, text));
	}

	static final TGDetectorPins SMALL = new TGDetectorPins(
		new TGPinnedFile("runtime.jar", TGDetectorPins.url("https://example.org/maven2/runtime.jar"), 3000, times("0", 64)),
		new TGPinnedFile("model.onnx", TGDetectorPins.url("https://example.org/v1/model.onnx"), 1000, times("0", 64)));

	private final DetectorTestSite site;
	private final Path folder;
	private final List<String> loaded = new ArrayList<String>();
	private final TGNoteDetector detector = (samples, rate) -> new ArrayList<TGPlayedNote>();
	private final TGDetectorInstall install;

	public TestDetectorInstall() throws IOException {
		site = new DetectorTestSite(SMALL);
		folder = Files.createTempDirectory("note-detector-").resolve("note-detector");
		install = new TGDetectorInstall(site.getPins(), folder, (runtime, model) -> {
			loaded.add(runtime.getFileName() + " " + model.getFileName());
			return detector;
		});
	}

	@AfterEach
	public void close() throws IOException {
		site.close();
		try (Stream<Path> paths = Files.walk(folder.getParent())) {
			paths.sorted((a, b) -> b.compareTo(a)).map(Path::toFile).forEach(java.io.File::delete);
		}
	}

	private List<String> held() throws IOException {
		try (Stream<Path> files = Files.list(folder)) {
			return files.map(file -> file.getFileName().toString()).sorted().collect(Collectors.toList());
		}
	}

	@Test
	public void tuxGuitarsPinsAreOnnxRuntime1311FromMavenCentralAndBasicPitch040FromGitHub() {
		TGDetectorPins pins = TGDetectorPins.PRODUCTION;
		assertEquals("https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.31.1/onnxruntime-1.31.1.jar", pins.getRuntime().getUrl().toString());
		assertEquals("onnxruntime-1.31.1.jar 50942631 854b4fae9b5202371eb8cd978d2e872eafb75664ef2db2f3c91f2b095b518b62", pinned(pins.getRuntime()));
		assertEquals("https://raw.githubusercontent.com/spotify/basic-pitch/v0.4.0/basic_pitch/saved_models/icassp_2022/nmp.onnx", pins.getModel().getUrl().toString());
		assertEquals("nmp.onnx 230444 2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec", pinned(pins.getModel()));
		assertEquals("48.8", pins.megabytes());
		assertEquals(Arrays.asList(pins.getRuntime(), pins.getModel()), pins.files());
	}

	private static String pinned(TGPinnedFile pinned) {
		return pinned.getName() + " " + pinned.getSize() + " " + pinned.getSha256();
	}

	@Test
	public void aPinNeedsASizeASha256AndAWebAddress() {
		assertThrows(IllegalArgumentException.class, () -> new TGPinnedFile("a", TGDetectorPins.url("https://a/a"), 0, times("0", 64)));
		assertThrows(IllegalArgumentException.class, () -> new TGPinnedFile("a", TGDetectorPins.url("https://a/a"), 1, times("0", 63)));
		assertThrows(IllegalArgumentException.class, () -> new TGPinnedFile("a", TGDetectorPins.url("https://a/a"), 1, times("A", 64)));
		assertThrows(IllegalArgumentException.class, () -> new TGPinnedFile("a", TGDetectorPins.url("file:/a"), 1, times("0", 64)));
		assertThrows(IllegalArgumentException.class, () -> TGDetectorPins.url("no address"));
		assertEquals("http://a/a", new TGPinnedFile("a", TGDetectorPins.url("http://a/a"), 1, times("0", 64)).getUrl().toString());
	}

	@Test
	public void aFileHoldsItsPinWhenItHasItsSizeAndSha256() throws IOException {
		Files.createDirectories(folder);
		Path file = folder.resolve("model.onnx");
		TGPinnedFile model = site.getPins().getModel();
		Files.write(file, site.served(model));
		assertTrue(model.isIn(file));
		Files.write(file, Arrays.copyOf(site.served(model), 999));
		assertFalse(model.isIn(file));
		byte[] changed = site.served(model).clone();
		changed[0] ^= 1;
		Files.write(file, changed);
		assertFalse(model.isIn(file));
		assertFalse(model.isIn(folder.resolve("missing")));
	}

	@Test
	public void theSha256OfAFileIsInLowercaseHexadecimal() throws IOException {
		assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", DetectorTestSite.sha256("abc".getBytes("US-ASCII")));
	}

	@Test
	public void notInstalledWhenAFileIsMissingDamagedWhenOneDiffersInstalledOnceEachIsItsPin() throws Exception {
		assertEquals(TGDetectorState.NOT_INSTALLED, install.state());
		install.install();
		assertEquals(TGDetectorState.INSTALLED, install.state());
		assertEquals(Arrays.asList("model.onnx", "runtime.jar"), held());
		assertArrayEquals(site.served(site.getPins().getRuntime()), Files.readAllBytes(folder.resolve("runtime.jar")));
		Files.write(folder.resolve("model.onnx"), new byte[1000]);
		assertEquals(TGDetectorState.DAMAGED, install.state());
		Files.delete(folder.resolve("runtime.jar"));
		assertEquals(TGDetectorState.NOT_INSTALLED, install.state());
	}

	@Test
	public void theDownloadIsAGetOfEachPinnedAddressWithAGenericUserAgent() throws Exception {
		install.install();
		List<DetectorTestSite.Request> requests = site.getRequests();
		assertEquals("GET /maven2/runtime.jar, GET /v1/model.onnx", requests.stream().map(request -> request.method + " " + request.path).collect(Collectors.joining(", ")));
		assertEquals(Arrays.asList("TuxGuitar"), requests.get(0).headers.get("user-agent"));
		assertEquals(Arrays.asList("*/*"), requests.get(1).headers.get("accept"));
	}

	@Test
	public void installingTwiceEndsTheSameAndOverAnInstallThatIsDamaged() throws Exception {
		install.install();
		Files.write(folder.resolve("model.onnx"), new byte[3]);
		install.install();
		assertEquals(TGDetectorState.INSTALLED, install.state());
		assertEquals(Arrays.asList("model.onnx", "runtime.jar"), held());
	}

	@Test
	public void aDamagedDownloadIsRefusedAndKeepsNothing() throws IOException {
		site.changeAByteOfTheModel();
		refusedAsDamaged();
	}

	@Test
	public void aDownloadCutShortIsDamaged() throws IOException {
		site.cutTheRuntimeShort();
		refusedAsDamaged();
	}

	private void refusedAsDamaged() throws IOException {
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, install::install);
		assertEquals("The note detector could not be installed: the download is damaged.", refused.getMessage());
		assertEquals(new ArrayList<String>(), held());
	}

	@Test
	public void aDownloadLongerThanItsPinIsDamagedAndReadNoFurtherThanOneByteMore() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		List<Long> got = new ArrayList<Long>();
		TGDownload.copy(new ByteArrayInputStream(new byte[200000]), out, 70001, bytes -> got.add(bytes));
		assertEquals(70001, out.size());
		assertEquals(Arrays.asList(65536L, 70001L), got);
	}

	@Test
	public void theDownloadTellsTheWatchHowFarItHasGotOfTheWhole() throws Exception {
		List<String> told = new ArrayList<String>();
		install.install((bytes, total) -> told.add(bytes + "/" + total));
		assertEquals("0/4000", told.get(0));
		assertEquals("4000/4000", told.get(told.size() - 1));
		assertTrue(told.contains("3000/4000"), told.toString());
		assertEquals(TGDetectorState.INSTALLED, install.state());
		assertEquals("1.2 of 48.8 MB", TGDownloadWatch.reading(1288490, TGDetectorPins.PRODUCTION.bytes()));
	}

	@Test
	public void aWatchThatSaysStopCancelsTheDownloadLeavingNothing() throws IOException {
		List<String> ended = new ArrayList<String>();
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> install.install(new TGDownloadWatch() {
			public boolean got(long bytes, long total) {
				return bytes < 3000;
			}

			public void ended() {
				ended.add("ended");
			}
		}));
		assertEquals("The download of the note detector was cancelled.", refused.getMessage());
		assertEquals(Arrays.asList("ended"), ended);
		assertEquals(new ArrayList<String>(), held());
		assertEquals(refused.getMessage(), assertThrows(TGScoringRefusal.class, () -> install.install((bytes, total) -> false)).getMessage());
		assertEquals(1, site.getRequests().size(), "cancelled before the first file: nothing more asked");
	}

	@Test
	public void aRuntimeLoadedInThisRunIsNotDownloadedAgainUntilTuxGuitarRestarts() {
		TGDetectorInstall held = new TGDetectorInstall(site.getPins(), folder, new TGDetectorLoading() {
			public TGNoteDetector load(Path runtime, Path model) {
				return detector;
			}

			public boolean holds(Path runtime) {
				return runtime.equals(folder.resolve("runtime.jar"));
			}
		});
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, held::install);
		assertEquals("The note detector is in use until TuxGuitar restarts. Restart TuxGuitar, then turn on scoring my takes again to download it again.", refused.getMessage());
		assertEquals(new ArrayList<DetectorTestSite.Request>(), site.getRequests());
		assertFalse(Files.exists(folder));
		TGDetectorLoading saysNothing = (runtime, model) -> detector;
		assertFalse(saysNothing.holds(folder.resolve("runtime.jar")), "a loading holds nothing unless it says");
	}

	@Test
	public void aSiteThatCannotBeReachedOrAnswersSomethingElseIsRefused() throws IOException {
		site.close();
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, install::install);
		assertEquals("The note detector could not be installed: the download site cannot be reached.", refused.getMessage());
		assertEquals(new ArrayList<String>(), held());
		TGDetectorPins wrong = new TGDetectorPins(SMALL.getRuntime(), SMALL.getModel());
		try (DetectorTestSite other = new DetectorTestSite(wrong)) {
			TGPinnedFile elsewhere = new TGPinnedFile("model.onnx", new java.net.URL(other.getPins().getModel().getUrl(), "/nothing"), 1000, other.getPins().getModel().getSha256());
			TGDetectorInstall missing = new TGDetectorInstall(new TGDetectorPins(other.getPins().getRuntime(), elsewhere), folder, (runtime, model) -> detector);
			assertEquals(refused.getMessage(), assertThrows(TGScoringRefusal.class, missing::install).getMessage());
		}
	}

	@Test
	public void aFolderThatCannotBeWrittenIsRefusedSayingWhich() throws IOException {
		Files.createDirectories(folder.getParent());
		Files.write(folder, new byte[1]);
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, install::install);
		assertEquals("The note detector could not be installed: its folder " + folder + " cannot be written.", refused.getMessage());
	}

	@Test
	public void theOfferSaysHowLargeTheDownloadIs() {
		TGDetectorInstall tuxGuitars = new TGDetectorInstall(TGDetectorPins.PRODUCTION, folder, null);
		assertEquals("The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?", tuxGuitars.offer(TGDetectorState.NOT_INSTALLED));
		assertEquals("The note detector is damaged. Download it again (48.8 MB)?", tuxGuitars.offer(TGDetectorState.DAMAGED));
		assertEquals("0.0", SMALL.megabytes());
	}

	@Test
	public void loadingMakesTheDetectorFromTheInstalledFiles() throws Exception {
		install.install();
		assertSame(detector, install.load());
		assertEquals(Arrays.asList("runtime.jar model.onnx"), loaded);
		assertEquals(folder, install.getFolder());
		assertSame(site.getPins(), install.getPins());
	}

	@Test
	public void tuxGuitarsInstallIsInItsUserFolderWithThePins() {
		TGDetectorInstall tuxGuitars = TGDetectorInstall.production();
		assertEquals(java.nio.file.Paths.get(app.tuxguitar.util.TGUserFileUtils.PATH_USER_DIR, "note-detector"), tuxGuitars.getFolder());
		assertSame(TGDetectorPins.PRODUCTION, tuxGuitars.getPins());
	}
}
