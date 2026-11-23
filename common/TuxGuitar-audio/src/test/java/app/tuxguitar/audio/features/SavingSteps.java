package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.TGSoundChain;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.file.TGWriteSongAction;
import app.tuxguitar.io.base.TGFileFormatException;
import app.tuxguitar.io.base.TGFileFormatManager;
import app.tuxguitar.io.base.TGSongReader;
import app.tuxguitar.io.base.TGSongReaderHandle;
import app.tuxguitar.io.base.TGSongStreamContext;
import app.tuxguitar.io.base.TGSongWriter;
import app.tuxguitar.io.base.TGSongWriterHandle;
import app.tuxguitar.io.gtp.GP5InputStream;
import app.tuxguitar.io.gtp.GP5OutputStream;
import app.tuxguitar.io.gtp.GTPSettings;
import app.tuxguitar.io.midi.MidiSongReader;
import app.tuxguitar.io.midi.MidiSongWriter;
import app.tuxguitar.io.tg.TGSongReaderImpl;
import app.tuxguitar.io.tg.TGStream;
import app.tuxguitar.midi.synth.TGProgram;
import app.tuxguitar.midi.synth.TGProgramElement;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.vst3.TGVst3Element;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Saving the song as a TuxGuitar file and opening it again, as the app does (TGWriteSongAction, TGReadSongAction with
 * the format code "tg"), and what the file holds. A reader of file format 2.0 is today's reader without TuxGuitar's
 * audio support (no take codec), as older versions and Android read.
 */
public class SavingSteps {

	private static final String VERSION_PREFIX = "TuxGuitar_file_format ";
	// the node that holds the TuxGuitar release a file was written with
	private static final String TG_VERSION = "<TGVersion[^>]*/>";
	// where a file's take entries are
	private static final String TAKES = "takes/";

	// the other file formats' writers and readers, as their plugins make them
	private static final Map<String, Supplier<TGSongWriter>> WRITERS = Map.of("MIDI", MidiSongWriter::new, "GP5", () -> new GP5OutputStream(new GTPSettings()));
	private static final Map<String, Function<TGContext, TGSongReader>> READERS = Map.of("MIDI", MidiSongReader::new, "GP5", context -> new GP5InputStream(new GTPSettings()));

	private final AudioWorld world;
	// the state each VST3 plugin gave when the song was saved, as the song keeps it, by track and place in the chain
	private Map<String, String> savedStates;
	// the song exported last, as read back
	private TGSong exported;

	public SavingSteps(AudioWorld world) {
		this.world = world;
	}

	@Given("I have saved the song as a TuxGuitar file")
	@When("I save the song as a TuxGuitar file")
	public void save() {
		world.setSaved(write());
		this.savedStates = pluginStates(world.song());
	}

	// the song as a TuxGuitar file, written as the app saves it
	byte[] write() {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, world.song());
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, world.fixture().songManager);
		context.setAttribute(TGWriteSongAction.ATTRIBUTE_OUTPUT_STREAM, file);
		context.setAttribute(TGWriteSongAction.ATTRIBUTE_FORMAT, TGStream.TG_FORMAT);
		TGActionManager.getInstance(world.fixture().context).execute(TGWriteSongAction.NAME, context);
		return file.toByteArray();
	}

	// the song as a TuxGuitar file, written as it is: the plugins are not asked for their states
	byte[] writeAsItIs() throws TGFileFormatException {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		TGSongWriterHandle handle = new TGSongWriterHandle();
		handle.setSong(world.song());
		handle.setFactory(world.fixture().songManager.getFactory());
		handle.setContext(new TGSongStreamContext());
		handle.setOutputStream(file);
		TGFileFormatManager.getInstance(world.fixture().context).findSongWriter(TGStream.TG_FORMAT).write(handle);
		return file.toByteArray();
	}

	// what the app shows as unsaved changes: the song, saved now, would not be the file saved last
	private boolean modified() throws IOException {
		return !entries(write()).equals(entries(world.saved()));
	}

	@Then("the song is modified")
	public void theSongIsModified() throws IOException {
		assertTrue(modified());
	}

	@Then("the song is not modified")
	public void theSongIsNotModified() throws IOException {
		assertFalse(modified());
	}

	@Then("the state of every VST3 plugin is byte for byte what the plugin gave when the song was saved")
	public void everyPluginStateIsWhatItWas() {
		assertTrue(this.savedStates.size() > 1 && !this.savedStates.containsValue(null), "states saved: " + this.savedStates);
		assertEquals(this.savedStates, pluginStates(world.song()));
	}

	// each VST3 plugin's state (component, then controller) as each track's chain keeps it, by track and place
	private Map<String, String> pluginStates(TGSong song) {
		Map<String, String> states = new LinkedHashMap<String, String>();
		song.getTracks().forEachRemaining(track -> {
			TGProgram chain = TGSoundChain.get(world.channel(track));
			List<TGProgramElement> elements = new ArrayList<TGProgramElement>(Collections.singletonList(chain.getReceiver()));
			IntStream.range(0, chain.countOutputs()).forEach(i -> elements.add(chain.getOutput(i)));
			elements.stream().filter(TGVst3Element::isVst3).forEach(element -> states.put(track.getNumber() + ":" + elements.indexOf(element), state(element)));
		});
		return states;
	}

	// all the element keeps of it (its state, and what its state keeps apart)
	private static String state(TGProgramElement element) {
		return (element.getParameters().containsKey("vst3.state") ? new TreeMap<String, String>(element.getParameters()).toString() : null);
	}

	@When("I save the song and open it again")
	public void saveAndOpenAgain() {
		save();
		openAgain();
	}

	@Given("I have opened it again")
	@When("I open it again")
	public void openAgain() {
		world.open(world.saved());
	}

	@When("I open the format {double} file {string}")
	public void openTheFile(double version, String name) throws IOException {
		byte[] file = resource(name);
		assertEquals(VERSION_PREFIX + version, entries(file).get("version.txt"), name);
		world.open(file);
	}

	@Then("the song has {int} track and {int} measures")
	public void theSongHas(int tracks, int measures) {
		TGSong song = world.song();
		assertEquals(tracks + " " + measures, song.countTracks() + " " + song.countMeasureHeaders());
	}

	@Then("the file's format version is {double}")
	@Then("it is saved as file format {double}")
	public void theFormatVersionIs(double version) throws IOException {
		assertEquals(VERSION_PREFIX + version, entries(world.saved()).get("version.txt"));
	}

	@Then("the file holds only {string} and {string}")
	public void theFileHoldsOnly(String first, String second) throws IOException {
		assertEquals(first + " " + second, String.join(" ", entries(world.saved()).keySet()));
	}

	@Then("its {string} is the golden file {string}, the TuxGuitar version aside")
	public void itIsTheGoldenFile(String entry, String golden) throws IOException {
		String expected = new String(resource(golden), StandardCharsets.UTF_8);
		assertEquals(expected.replaceAll(TG_VERSION, ""), entries(world.saved()).get(entry).replaceAll(TG_VERSION, ""));
	}

	// the message of the innermost cause of the refusal
	@Then("a reader of file format {double} refuses it with {string}")
	public void aReaderRefusesIt(double version, String message) {
		assertEquals(2.0, version, 0.0, "the only older reader kept");
		Throwable refusal = assertThrows(TGFileFormatException.class, () -> readAsFormat20(world.saved()));
		while (refusal.getCause() != null) {
			refusal = refusal.getCause();
		}
		assertEquals(message, refusal.getMessage());
	}

	@Then("a reader of file format {double} opens it with {int} measures")
	public void aReaderOpensIt(double version, int measures) throws TGFileFormatException {
		assertEquals(2.0, version, 0.0, "the only older reader kept");
		assertEquals(measures, readAsFormat20(world.saved()).countMeasureHeaders());
	}

	// the channel's General MIDI program by name, then the keys of its parameters with the prefix
	@Then("a reader of file format {double} finds track {int}'s channel on the General MIDI program {string} with no {string} keys")
	public void aReaderFindsTheGeneralMidiProgram(double version, int number, String program, String prefix) throws TGFileFormatException {
		assertEquals(2.0, version, 0.0, "the only older reader kept");
		TGSong song = readAsFormat20(world.saved());
		TGChannel channel = world.fixture().songManager.getChannel(song, world.fixture().songManager.getTrack(song, number).getChannelId());
		List<String> keys = new ArrayList<String>();
		channel.getParameters().forEachRemaining(parameter -> keys.add(parameter.getKey()));
		keys.removeIf(key -> !key.startsWith(prefix + "."));
		assertEquals(program + " " + Collections.emptyList(), TGMessagesManager.getMidiInstrument(channel.getProgram()).getName() + " " + keys);
	}

	static TGSong readAsFormat20(byte[] file) throws TGFileFormatException {
		TGSongReaderHandle handle = new TGSongReaderHandle();
		handle.setFactory(new app.tuxguitar.song.factory.TGFactory());
		handle.setInputStream(new ByteArrayInputStream(file));
		new TGSongReaderImpl().read(handle);
		return handle.getSong();
	}

	// the saved file with every take entry replaced by bytes that are no wave file
	@Given("the takes in the saved file are not wave files")
	public void theTakesAreNotWaveFiles() throws IOException {
		this.damage(name -> name.startsWith(TAKES));
	}

	// the saved file with the entry of its first take (the first one its first audio track plays) replaced so
	@Given("the first take in the saved file is not a wave file")
	public void theFirstTakeIsNotAWaveFile() throws IOException {
		this.damage(name -> name.startsWith(TAKES + "1."));
	}

	// the saved file with the entries named replaced by bytes that are no wave file, every other entry as it was
	private void damage(Predicate<String> named) throws IOException {
		ByteArrayOutputStream damaged = new ByteArrayOutputStream();
		try (ZipInputStream saved = new ZipInputStream(new ByteArrayInputStream(world.saved())); ZipOutputStream zip = new ZipOutputStream(damaged)) {
			for (ZipEntry entry = saved.getNextEntry(); entry != null; entry = saved.getNextEntry()) {
				zip.putNextEntry(new ZipEntry(entry.getName()));
				zip.write(damaged(named.test(entry.getName()), saved.readAllBytes()));
			}
		}
		world.setSaved(damaged.toByteArray());
	}

	// what an entry of the saved file holds once damaged, if it is: no wave file; as it was otherwise
	private static byte[] damaged(boolean damaged, byte[] held) {
		return (damaged ? "not a wave file".getBytes(StandardCharsets.US_ASCII) : held);
	}

	// what the app's warning reads once the song is open: the reader's warnings opening the file opened last
	@Then("opening it warned {string}")
	public void openingItWarned(String warning) {
		assertEquals(List.of(warning), world.warnings());
	}

	@Then("the file's take entries are byte for byte those of the file opened")
	public void theTakeEntriesAreThoseOfTheFileOpened() throws IOException {
		Map<String, String> opened = takeEntries(world.opened());
		assertFalse(opened.isEmpty(), "the file opened has take entries");
		assertEquals(opened, takeEntries(world.saved()));
	}

	// the file's take entries by name, each byte one character
	private static Map<String, String> takeEntries(byte[] file) throws IOException {
		Map<String, String> takes = new LinkedHashMap<String, String>(entries(file, StandardCharsets.ISO_8859_1));
		takes.keySet().removeIf(name -> !name.startsWith(TAKES));
		return takes;
	}

	// the file's entries, in order, by name, as text
	static Map<String, String> entries(byte[] file) throws IOException {
		return entries(file, StandardCharsets.UTF_8);
	}

	private static Map<String, String> entries(byte[] file, Charset charset) throws IOException {
		Map<String, String> entries = new LinkedHashMap<String, String>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				entries.put(entry.getName(), new String(zip.readAllBytes(), charset));
			}
		}
		return entries;
	}

	// another file format, as TuxGuitar's plugins write it (the export goes through the write action, as the app's), then
	// as they read it back
	@When("I export the song as a {word} file")
	public void export(String format) throws TGFileFormatException {
		TGSongWriter writer = WRITERS.get(format).get();
		TGSongReader reader = READERS.get(format).apply(world.fixture().context);
		TGFileFormatManager.getInstance(world.fixture().context).addWriter(writer);
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		TGActionContext context = new TGActionContext() {
		};
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, world.song());
		context.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, world.fixture().songManager);
		context.setAttribute(TGWriteSongAction.ATTRIBUTE_OUTPUT_STREAM, file);
		context.setAttribute(TGWriteSongAction.ATTRIBUTE_FORMAT, writer.getFileFormat());
		TGActionManager.getInstance(world.fixture().context).execute(TGWriteSongAction.NAME, context);
		TGSongReaderHandle handle = new TGSongReaderHandle();
		handle.setFactory(world.fixture().songManager.getFactory());
		handle.setContext(new TGSongStreamContext());
		handle.setInputStream(new ByteArrayInputStream(file.toByteArray()));
		reader.read(handle);
		this.exported = handle.getSong();
	}

	@Then("TuxGuitar reads the exported file back with {int} track")
	public void readsTheExportedFileBackWith(int tracks) {
		assertEquals(tracks, this.exported.countTracks());
	}

	@Then("TuxGuitar reads the exported file back with track {int} on the General MIDI program {string}")
	public void readsTheExportedFileBackOnTheProgram(int number, String program) {
		TGTrack track = world.fixture().songManager.getTrack(this.exported, number);
		TGChannel channel = world.fixture().songManager.getChannel(this.exported, track.getChannelId());
		assertEquals(program, TGMessagesManager.getMidiInstrument(channel.getProgram()).getName());
	}

	// a file of the features folder
	private static byte[] resource(String name) throws IOException {
		try (InputStream in = SavingSteps.class.getResourceAsStream("/features/" + name)) {
			return in.readAllBytes();
		}
	}
}
