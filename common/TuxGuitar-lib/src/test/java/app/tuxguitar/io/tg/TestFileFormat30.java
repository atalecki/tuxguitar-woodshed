package app.tuxguitar.io.tg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

import app.tuxguitar.io.base.TGFileFormatException;
import app.tuxguitar.io.base.TGSongReaderHandle;
import app.tuxguitar.io.base.TGSongWriterHandle;
import app.tuxguitar.practice.PracticeRefusals;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGMessagesManager;

/**
 * File format 3.0: a song with an audio channel keeps its takes (each one an entry of the file, encoded by the take
 * codec TuxGuitar's audio support gives), where they play, the takes chosen, each audio track's next take number and
 * each audio channel's input channels, and the results of its takes. A reader without a take codec (format 2.0: today's
 * reader, Android's) refuses such a file as one of a newer version.
 *
 * The song has 3 measures of 4/4; track 2 records input channel 1 (mono), track 3 the pair 2 and 1 (stereo).
 */
public class TestFileFormat30 {

	// the message keys stand for the messages: none are loaded here
	private static final String PLEASE_UPGRADE = "error.new-major-version";

	// a take's samples as text: its rate, then each channel's samples
	private static class TextCodec implements TGTakeCodec {
		public String getExtension() {
			return "take";
		}

		public void write(TGTake take, OutputStream out) throws IOException {
			DataOutputStream data = new DataOutputStream(out);
			data.writeInt(take.getSampleRate());
			data.writeInt(take.countChannels());
			data.writeInt(take.countSamples());
			for (int channel = 0; channel < take.countChannels(); channel++) {
				write(take, channel, data);
			}
			data.flush();
		}

		private static void write(TGTake take, int channel, DataOutputStream data) throws IOException {
			for (int i = 0; i < take.countSamples(); i++) {
				data.writeFloat(take.getSample(channel, i));
			}
		}

		public TGTake read(InputStream in) throws IOException {
			DataInputStream data = new DataInputStream(in);
			int rate = data.readInt();
			float[][] samples = new float[data.readInt()][data.readInt()];
			for (float[] channel : samples) {
				read(channel, data);
			}
			return TGTake.adopt(0, samples, rate);
		}

		private static void read(float[] channel, DataInputStream data) throws IOException {
			for (int i = 0; i < channel.length; i++) {
				channel[i] = data.readFloat();
			}
		}
	}

	private final TGFactory factory = new TGFactory();
	private final TGSongManager songManager = new TGSongManager(this.factory);
	private final TGSong song = this.songManager.newSong();
	private final TGTake first = new TGTake(1, new float[] {0.25f, -0.5f, 0.125f}, 44100);
	private final TGTake second = new TGTake(2, new float[][] {{0.5f, 0.75f}, {-1.5f, 2f}}, 48000);

	public TestFileFormat30() {
		this.songManager.addNewMeasureBeforeEnd(this.song);
		this.songManager.addNewMeasureBeforeEnd(this.song);
		this.songManager.addAudioTrack(this.song, TGAudioInput.mono(1));
		this.songManager.addAudioTrack(this.song, TGAudioInput.stereo(2, 1));
	}

	private TGTrack track(TGSong song, int number) {
		return song.getTrack(number - 1);
	}

	private TGMeasure measure(TGSong song, int track, int number) {
		return track(song, track).getMeasure(number - 1);
	}

	private byte[] write(TGSong song, TGTakeCodec codec) throws TGFileFormatException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		TGSongWriterHandle handle = new TGSongWriterHandle();
		handle.setFactory(this.factory);
		handle.setSong(song);
		handle.setOutputStream(bytes);
		TGSongWriterImpl writer = new TGSongWriterImpl();
		writer.setTakeCodec(codec);
		writer.write(handle);
		return bytes.toByteArray();
	}

	private TGSong read(byte[] file, TGTakeCodec codec) throws TGFileFormatException {
		return opened(file, codec).getSong();
	}

	// the reader's handle once it read the file: the song, and what the reader warns about it
	private TGSongReaderHandle opened(byte[] file, TGTakeCodec codec) throws TGFileFormatException {
		TGSongReaderHandle handle = new TGSongReaderHandle();
		handle.setFactory(this.factory);
		handle.setInputStream(new ByteArrayInputStream(file));
		TGSongReaderImpl reader = new TGSongReaderImpl();
		reader.setTakeCodec(codec);
		reader.read(handle);
		return handle;
	}

	private TGSong reopened() throws TGFileFormatException {
		return read(write(this.song, new TextCodec()), new TextCodec());
	}

	// the entries of the file, in order, then what version.txt says
	private static String entries(byte[] file) throws IOException {
		Map<String, byte[]> entries = unzip(file);
		return String.join(" ", entries.keySet()) + " | " + new String(entries.get("version.txt"), StandardCharsets.UTF_8);
	}

	private static String samples(TGTake take) {
		List<String> channels = IntStream.range(0, take.countChannels()).mapToObj(channel -> IntStream.range(0, take.countSamples())
			.mapToObj(i -> Float.toString(take.getSample(channel, i))).collect(Collectors.joining(" "))).collect(Collectors.toList());
		return "take " + take.getNumber() + " at " + take.getSampleRate() + ": " + channels;
	}

	private static String clips(TGMeasure measure) {
		StringJoiner clips = new StringJoiner(", ");
		for (TGTakeClip clip : measure.getTakeClips()) {
			clips.add(clip.getTake().getNumber() + "/" + clip.getSource().getNumber() + " " + clip.getStart() + "-" + clip.getEnd() + " from " + clip.getFirstSample() + " at " + clip.getTempo());
		}
		return clips.toString();
	}

	private static String innermostMessage(Throwable thrown) {
		Throwable cause = thrown;
		while (cause.getCause() != null) {
			cause = cause.getCause();
		}
		return cause.getMessage();
	}

	@Test
	public void aSongWithAnAudioChannelIsFormat30WithAnEntryPerTake() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 3, 2).addTakeClip(new TGTakeClip(this.second, 960, 1920, 0, 96.5));

		assertEquals("version.txt content.xml takes/1.take takes/2.take | TuxGuitar_file_format 3.0", entries(write(this.song, new TextCodec())));
	}

	@Test
	public void anAudioTrackWithoutTakesIsFormat30Too() throws Exception {
		assertEquals("version.txt content.xml | TuxGuitar_file_format 3.0", entries(write(this.song, new TextCodec())));
	}

	@Test
	public void aSongWithoutAudioChannelsStaysFormat20() throws Exception {
		TGSong plain = this.songManager.newSong();

		assertEquals("version.txt content.xml | TuxGuitar_file_format 2.0", entries(write(plain, new TextCodec())));
	}

	@Test
	public void takesComeBackSampleForSampleAtTheirRates() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 3, 2).addTakeClip(new TGTakeClip(this.second, 960, 1920, 0, 96.5));
		TGSong reopened = reopened();

		assertEquals("take 1 at 44100: [0.25 -0.5 0.125] | take 2 at 48000: [0.5 0.75, -1.5 2.0]",
			samples(measure(reopened, 2, 1).getTakeClips().get(0).getTake()) + " | " + samples(measure(reopened, 3, 2).getTakeClips().get(0).getTake()));
	}

	// a pasted take plays the samples of another (its source); measure 3 chose take 1
	@Test
	public void clipsTheirSourcesAndTheChosenTakesComeBack() throws Exception {
		TGTake pasted = new TGTake(3, new float[0], 44100);
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 2, 3).addTakeClip(new TGTakeClip(this.first, 0, 1920, 7, 90.25));
		measure(this.song, 2, 3).addTakeClip(new TGTakeClip(pasted, this.second, 1920, 3840, 1, 96.5));
		measure(this.song, 2, 3).setChosenTake(this.first);
		TGSong reopened = reopened();

		assertEquals("1/1 0-3840 from 0 at 120.0 | 1/1 0-1920 from 7 at 90.25, 3/2 1920-3840 from 1 at 96.5 | take 1",
			clips(measure(reopened, 2, 1)) + " | " + clips(measure(reopened, 2, 3)) + " | take " + measure(reopened, 2, 3).getChosenTake().getNumber());
	}

	// the id the song's practice history is kept under is saved in format 3.0 as in 2.0
	@Test
	public void aSongWithAudioKeepsItsProgressId() throws Exception {
		this.song.setProgressId("at-722e9114798aef4933462a976b64601f");

		assertEquals("at-722e9114798aef4933462a976b64601f", reopened().getProgressId());
	}

	// takes are shared, never copied: one take in two measures, and in a cloned track, is one take after reopening
	@Test
	public void aTakeSharedByMeasuresAndTracksStaysShared() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 2, 2).addTakeClip(new TGTakeClip(this.first, 0, 3840, 88200, 120.0));
		measure(this.song, 3, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		TGSong reopened = reopened();
		TGTake take = measure(reopened, 2, 1).getTakeClips().get(0).getTake();

		assertSame(take, measure(reopened, 2, 2).getTakeClips().get(0).getTake());
		assertSame(take, measure(reopened, 3, 1).getTakeClips().get(0).getSource());
	}

	private static String recordedAt(TGTake take) {
		return (take.getRecordedAt().isPresent() ? String.valueOf(take.getRecordedAt().getAsLong()) : "none");
	}

	// when a take was recorded is an attribute of its TGTake node (a reader that does not know it reads the node's id and
	// number as before); a take without one, as a TuxGuitar that did not keep it saved, comes back without
	@Test
	public void whenEachTakeWasRecordedComesBackAndATakeWithoutOneHasNone() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first.recordedAt(1795421700000L), 0, 3840, 0, 120.0));
		measure(this.song, 3, 2).addTakeClip(new TGTakeClip(this.second, 960, 1920, 0, 96.5));
		byte[] file = write(this.song, new TextCodec());
		TGSong reopened = read(file, new TextCodec());
		String content = new String(unzip(file).get("content.xml"), StandardCharsets.UTF_8);

		assertEquals("1795421700000 none | true", recordedAt(measure(reopened, 2, 1).getTakeClips().get(0).getTake()) + " "
			+ recordedAt(measure(reopened, 3, 2).getTakeClips().get(0).getTake()) + " | " + content.contains("<TGTake id=\"1\" number=\"1\" recordedAt=\"1795421700000\"/>"));
	}

	// a take kept aside (by a practice session) is an attribute of its TGTake node, so it still plays only where chosen
	// once read; any other take has none and comes back as it was
	@Test
	public void aTakeKeptAsideComesBackAside() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first.aside(), 0, 3840, 0, 120.0));
		measure(this.song, 3, 2).addTakeClip(new TGTakeClip(this.second, 960, 1920, 0, 96.5));
		byte[] file = write(this.song, new TextCodec());
		TGSong reopened = read(file, new TextCodec());
		String content = new String(unzip(file).get("content.xml"), StandardCharsets.UTF_8);

		assertEquals("true false | true 1", measure(reopened, 2, 1).getTakeClips().get(0).getTake().isAside() + " "
			+ measure(reopened, 3, 2).getTakeClips().get(0).getTake().isAside() + " | " + content.contains("<TGTake aside=\"true\" id=\"1\" number=\"1\"/>") + " "
			+ (content.split("aside=", -1).length - 1));
	}

	// checked where it comes in: a time that is not a whole number (another program's, a later TuxGuitar's) is none, and
	// the take opens without it
	@Test
	public void aRecordedTimeThatIsNotAWholeNumberOpensAsNone() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first.recordedAt(1795421700000L), 0, 3840, 0, 120.0));
		TGSong reopened = read(renamed(write(this.song, new TextCodec()), "recordedAt=\"1795421700000\"", "recordedAt=\"2026-11-23\""), new TextCodec());

		assertEquals("none 1/1 0-3840 from 0 at 120.0", recordedAt(measure(reopened, 2, 1).getTakeClips().get(0).getTake()) + " " + clips(measure(reopened, 2, 1)));
	}

	@Test
	public void eachAudioTracksInputAndNextTakeNumberComeBack() throws Exception {
		track(this.song, 2).setNextTakeNumber(4);
		track(this.song, 3).setNextTakeNumber(2);
		TGSong reopened = reopened();
		TGAudioInput mono = this.songManager.getChannel(reopened, track(reopened, 2).getChannelId()).getAudioInput();
		TGAudioInput stereo = this.songManager.getChannel(reopened, track(reopened, 3).getChannelId()).getAudioInput();

		String inputs = mono.countChannels() + ":" + mono.getChannel(0) + " " + stereo.countChannels() + ":" + stereo.getChannel(0) + "," + stereo.getChannel(1);
		String numbers = track(reopened, 2).getNextTakeNumber() + " " + track(reopened, 3).getNextTakeNumber();

		assertEquals("1:1 2:2,1 | 4 2 | false", inputs + " | " + numbers + " | " + track(reopened, 1).isAudio());
	}

	// format 2.0's reader (no take codec) refuses a format 3.0 file as one of a newer version, though it holds entries
	// format 2.0 does not have
	@Test
	public void aReaderWithoutTakeCodecRefusesFormat30AsANewerVersion() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		byte[] file = write(this.song, new TextCodec());

		TGFileFormatException refused = assertThrows(TGFileFormatException.class, () -> read(file, null));
		assertEquals(TGMessagesManager.getProperty(PLEASE_UPGRADE), innermostMessage(refused));
	}

	// with a take codec: format 4.0 is newer, whatever it holds; an entry neither format knows is refused, and so are
	// takes in format 2.0, which has none
	@Test
	public void aReaderWithATakeCodecRefusesNewerVersionsAndEntriesTheVersionDoesNotHave() throws Exception {
		String newer = refusal("TuxGuitar_file_format 4.0", "version.txt", "content.xml", "takes/1.take");
		String unknown = refusal("TuxGuitar_file_format 3.0", "version.txt", "content.xml", "other.bin");
		String takesIn20 = refusal("TuxGuitar_file_format 2.0", "version.txt", "content.xml", "takes/1.take");

		String unsupported = TGMessagesManager.getProperty("error.unsupported-format");
		assertEquals(TGMessagesManager.getProperty(PLEASE_UPGRADE) + " | " + unsupported + " | " + unsupported, newer + " | " + unknown + " | " + takesIn20);
	}

	// without version.txt or content.xml a file is not a TuxGuitar file
	@Test
	public void aFileWithoutItsVersionOrItsContentIsRefused() throws Exception {
		String noVersion = refusal("TuxGuitar_file_format 3.0", "content.xml");
		String noContent = refusal("TuxGuitar_file_format 3.0", "version.txt");

		String unsupported = TGMessagesManager.getProperty("error.unsupported-format");
		assertEquals(unsupported + " | " + unsupported, noVersion + " | " + noContent);
	}

	// a song's file whose version is none, or older than format 2.0 (read by the readers of older formats)
	@Test
	public void aFileOfNoVersionOrOfAnOlderOneIsRefused() throws Exception {
		Map<String, byte[]> entries = unzip(write(this.songManager.newSong(), null));
		entries.put("version.txt", "TuxGuitar_file_format".getBytes(StandardCharsets.UTF_8));
		assertThrows(TGFileFormatException.class, () -> read(rezip(entries), new TextCodec()));
		entries.put("version.txt", "TuxGuitar_file_format 1.5".getBytes(StandardCharsets.UTF_8));
		assertThrows(TGFileFormatException.class, () -> read(rezip(entries), new TextCodec()));
	}

	// content.xml names a take whose entry is not in the file
	@Test
	public void aTakeWithoutItsEntryIsRefused() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		Map<String, byte[]> entries = unzip(write(this.song, new TextCodec()));
		entries.remove("takes/1.take");

		assertEquals("No entry for take 1", innermostMessage(assertThrows(TGFileFormatException.class, () -> read(rezip(entries), new TextCodec()))));
	}

	// a codec that cannot read the takes recorded at the rates given, each refused with its reason; it reads the others
	private static TGTakeCodec refusing(Map<Integer, String> reasons) {
		return new TextCodec() {
			public TGTake read(InputStream in) throws IOException {
				TGTake take = super.read(in);
				if (reasons.containsKey(take.getSampleRate())) {
					throw new IOException(reasons.get(take.getSampleRate()));
				}
				return take;
			}
		};
	}

	// a take its codec cannot read: the song opens without its samples (it plays silence where it was) and the reader
	// warns that it was left out, and why; the other takes are read as they were
	@Test
	public void aTakeTheCodecCannotReadIsLeftOutSayingSoAndWhyTheOthersRead() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 3, 1).addTakeClip(new TGTakeClip(this.second, 0, 3840, 0, 120.0));
		byte[] file = write(this.song, new TextCodec());
		TGTakeCodec codec = refusing(Map.of(44100, "Not a take"));
		TGSong opened = read(file, codec);
		TGMeasure left = measure(opened, 2, 1);
		TGMeasure read = measure(opened, 3, 1);

		assertEquals("A take in this song could not be read and was left out: Not a take | 1/1 0-3840 from 0 at 120.0 with 0 samples"
			+ " | take 2 at 48000: [0.5 0.75, -1.5 2.0]",
			PracticeRefusals.english(() -> warnings(file, codec)) + " | " + clips(left) + " with " + left.getTakeClips().get(0).getSource().countSamples()
				+ " samples | " + samples(read.getTakeClips().get(0).getSource()));
	}

	// several takes left out: one warning, how many and each reason once, in TuxGuitar's language (English, then a
	// made-up German), as for one
	@Test
	public void takesTheCodecCannotReadAreLeftOutInOneWarningInTuxGuitarsLanguage() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 2, 2).addTakeClip(new TGTakeClip(new TGTake(3, new float[] {0.5f}, 22050), 3840, 7680, 0, 120.0));
		measure(this.song, 3, 1).addTakeClip(new TGTakeClip(this.second, 0, 3840, 0, 120.0));
		byte[] file = write(this.song, new TextCodec());
		TGTakeCodec one = refusing(Map.of(44100, "Not a take"));
		TGTakeCodec three = refusing(Map.of(44100, "Not a take", 22050, "Not a take", 48000, "Ends early"));
		Map<String, String> german = Map.of("audio.take.warning.left-out", "Eine Aufnahme in diesem Lied ließ sich nicht lesen und fehlt: {0}",
			"audio.take.warning.left-out-several", "{0} Aufnahmen in diesem Lied ließen sich nicht lesen und fehlen: {1}");

		assertEquals("A take in this song could not be read and was left out: Not a take"
			+ " | 3 takes in this song could not be read and were left out: Not a take; Ends early"
			+ " | Eine Aufnahme in diesem Lied ließ sich nicht lesen und fehlt: Not a take"
			+ " | 3 Aufnahmen in diesem Lied ließen sich nicht lesen und fehlen: Not a take; Ends early",
			PracticeRefusals.said(Map.of(), () -> warnings(file, one) + " | " + warnings(file, three))
				+ " | " + PracticeRefusals.said(german, () -> warnings(file, one) + " | " + warnings(file, three)));
	}

	// a take left out is saved back as its entry was, byte for byte: a codec that reads it finds it again where it was,
	// with nothing to warn about
	@Test
	public void aTakeLeftOutIsSavedBackAsItsEntryWas() throws Exception {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		byte[] file = write(this.song, new TextCodec());
		byte[] saved = write(read(file, refusing(Map.of(44100, "Not a take"))), new TextCodec());
		TGSongReaderHandle reopened = opened(saved, new TextCodec());
		TGMeasure measure = measure(reopened.getSong(), 2, 1);

		assertEquals("same entry: true | [] | take 1 at 44100: [0.25 -0.5 0.125] | 1/1 0-3840 from 0 at 120.0",
			"same entry: " + Arrays.equals(unzip(file).get("takes/1.take"), unzip(saved).get("takes/1.take")) + " | "
				+ reopened.getWarnings() + " | " + samples(measure.getTakeClips().get(0).getSource()) + " | " + clips(measure));
	}

	// ---- the results of takes ----

	// a result with a verdict of each kind (a wrong pitch of each why), two extra notes and what the tab held in two
	// measures, numbers that are not round among them
	private static TGTakeScore result(String preset) {
		List<TGNoteVerdict> verdicts = Arrays.asList(TGNoteVerdict.played(new TGScoredNote(1, 0, 1, 0, false, 64, true, false), -12.3, 0.875, 0.98, 1.0 / 3),
			TGNoteVerdict.wrongPitch(new TGScoredNote(1, 480, 1, 4, true, 68, false, false), TGNoteVerdict.WrongPitch.PLAYED, 6712, 6800),
			TGNoteVerdict.wrongPitch(new TGScoredNote(1, 960, 2, 1, false, 60, true, false), TGNoteVerdict.WrongPitch.BENT, 6650, 6200),
			TGNoteVerdict.wrongPitch(new TGScoredNote(1, 1920, 3, 2, false, 57, false, false), TGNoteVerdict.WrongPitch.TRILL_WITHOUT, 5900, 5700),
			TGNoteVerdict.missed(new TGScoredNote(2, 0, 6, 0, false, 40, true, false)),
			TGNoteVerdict.notScored(new TGScoredNote(2, 960, 5, 3, false, 48, false, true)));
		Map<Integer, String> digests = new LinkedHashMap<Integer, String>();
		digests.put(2, "fedcba9876543210");
		digests.put(1, "0123456789abcdef");
		return new TGTakeScore(1, preset, 1795432500000L, -19.75, verdicts, Arrays.asList(new TGExtraNote(2, 1920, 100.4, 6900), new TGExtraNote(3, 0, 0.1, -5150)),
			digests);
	}

	// everything a result holds, as text
	private static String text(TGTakeScore score) {
		StringJoiner text = new StringJoiner(" | ");
		text.add(score.getTabTrack() + " " + score.getPreset() + " " + score.getScoredAt() + " " + score.getTuning() + " " + score.getTabDigests());
		score.getVerdicts().forEach(verdict -> text.add(text(verdict)));
		score.getExtraNotes().forEach(extra -> text.add(extra.getMeasure() + " " + extra.getBeat() + " " + extra.getOffset() + " " + extra.getCents()));
		return text.toString();
	}

	private static String text(TGNoteVerdict verdict) {
		TGScoredNote note = verdict.getNote();
		String text = verdict.getKind() + " " + note.getMeasure() + " " + note.getBeat() + " " + note.getString() + ":" + note.getFret() + " " + note.isGrace() + " "
			+ note.getKey() + " " + note.isJudgedOnLength() + " " + note.isTimingOnly();
		if (verdict instanceof TGNoteVerdict.Played) {
			TGNoteVerdict.Played played = (TGNoteVerdict.Played) verdict;
			return text + " " + played.getOffset() + " " + played.getTimingCredit() + " " + played.getHeld() + " " + played.getLengthCredit();
		}
		if (verdict instanceof TGNoteVerdict.WrongPitched) {
			TGNoteVerdict.WrongPitched wrong = (TGNoteVerdict.WrongPitched) verdict;
			return text + " " + wrong.getWhy() + " " + wrong.getPlayedCents() + " " + wrong.getExpectedCents();
		}
		return text;
	}

	// take 1 plays measure 1 of track 2, take 2 measure 2 of track 3; each track keeps a result of its take
	private void scoreBothTakes() {
		measure(this.song, 2, 1).addTakeClip(new TGTakeClip(this.first, 0, 3840, 0, 120.0));
		measure(this.song, 3, 2).addTakeClip(new TGTakeClip(this.second, 0, 3840, 0, 120.0));
		track(this.song, 2).setTakeScore(this.first, result("Strict"));
		track(this.song, 3).setTakeScore(this.second, result("Relaxed"));
	}

	// the take of the first clip of the measure
	private static TGTake takeOf(TGMeasure measure) {
		return measure.getTakeClips().get(0).getTake();
	}

	@Test
	public void eachTakesResultComesBackWithItsTrackWithEveryVerdictExtraNoteAndDigest() throws Exception {
		scoreBothTakes();
		TGSong reopened = reopened();
		TGTake first = takeOf(measure(reopened, 2, 1));
		TGTake second = takeOf(measure(reopened, 3, 2));

		assertNotNull(track(reopened, 2).getTakeScore(first));
		assertEquals(text(result("Strict")), text(track(reopened, 2).getTakeScore(first)));
		assertEquals(text(result("Relaxed")), text(track(reopened, 3).getTakeScore(second)));
		assertNull(track(reopened, 3).getTakeScore(first));
	}

	// a take that no measure plays is not saved, nor is its result
	@Test
	public void theResultOfATakeNoMeasurePlaysIsNotSaved() throws Exception {
		track(this.song, 2).setTakeScore(this.first, result("Normal"));
		String content = new String(unzip(write(this.song, new TextCodec())).get("content.xml"), StandardCharsets.UTF_8);

		assertEquals(false, content.contains("TGTakeScore"), content);
	}

	// a reader that does not know results (one older than them) skips their nodes, as it skips any node it does not know:
	// the song opens with its takes, without results
	@Test
	public void aReaderThatDoesNotKnowResultsOpensTheSongWithItsTakesWithoutThem() throws Exception {
		scoreBothTakes();
		TGSong reopened = read(renamed(write(this.song, new TextCodec()), "TGTakeScore", "TGOlderUnknown"), new TextCodec());

		assertEquals("1/1 0-3840 from 0 at 120.0 | null", clips(measure(reopened, 2, 1)) + " | " + track(reopened, 2).getTakeScore(takeOf(measure(reopened, 2, 1))));
	}

	// a later TuxGuitar may add nodes and values: nodes inside a result it does not know are skipped, a value it does not
	// know leaves that result out
	@Test
	public void aResultWithNodesTheReaderDoesNotKnowReadsAsItWasOneWithAValueItDoesNotKnowIsLeftOut() throws Exception {
		scoreBothTakes();
		byte[] file = write(this.song, new TextCodec());
		TGSong later = read(renamed(file, "<TGTabDigest ", "<TGLater value=\"1\"/><TGTabDigest "), new TextCodec());
		TGSong unknownKind = read(renamed(file, "kind=\"MISSED\"", "kind=\"LATER\""), new TextCodec());
		TGSong unknownTruth = read(renamed(file, "grace=\"true\"", "grace=\"yes\""), new TextCodec());

		assertEquals(text(result("Strict")), text(track(later, 2).getTakeScore(takeOf(measure(later, 2, 1)))));
		assertEquals("null null 1/1 0-3840 from 0 at 120.0", track(unknownKind, 2).getTakeScore(takeOf(measure(unknownKind, 2, 1))) + " "
			+ track(unknownTruth, 2).getTakeScore(takeOf(measure(unknownTruth, 2, 1))) + " " + clips(measure(unknownKind, 2, 1)));
	}

	// a result naming a take the file does not have is left out
	@Test
	public void aResultOfATakeTheFileDoesNotHaveIsLeftOut() throws Exception {
		scoreBothTakes();
		TGSong reopened = read(renamed(write(this.song, new TextCodec()), " take=\"1\" tuning=", " take=\"9\" tuning="), new TextCodec());

		assertEquals("null true", track(reopened, 2).getTakeScore(takeOf(measure(reopened, 2, 1))) + " "
			+ (track(reopened, 3).getTakeScore(takeOf(measure(reopened, 3, 2))) != null));
	}

	// the file with each text in content.xml replaced by another
	private static byte[] renamed(byte[] file, String text, String by) throws IOException {
		Map<String, byte[]> entries = unzip(file);
		String content = new String(entries.get("content.xml"), StandardCharsets.UTF_8);
		assertEquals(true, content.contains(text), text);
		entries.put("content.xml", content.replace(text, by).getBytes(StandardCharsets.UTF_8));
		return rezip(entries);
	}

	// the reader's warnings opening the file, joined
	private String warnings(byte[] file, TGTakeCodec codec) {
		try {
			return String.join(" / ", opened(file, codec).getWarnings());
		} catch (TGFileFormatException e) {
			throw new AssertionError(e);
		}
	}

	// why a reader with a take codec refuses a file of the entries named, each holding the version's text
	private String refusal(String version, String... names) throws IOException {
		byte[] file = zip(version, names);
		return innermostMessage(assertThrows(TGFileFormatException.class, () -> read(file, new TextCodec())));
	}

	private static Map<String, byte[]> unzip(byte[] file) throws IOException {
		Map<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				entries.put(entry.getName(), zip.readAllBytes());
			}
		}
		return entries;
	}

	private static byte[] rezip(Map<String, byte[]> entries) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
				zip.putNextEntry(new ZipEntry(entry.getKey()));
				zip.write(entry.getValue());
				zip.closeEntry();
			}
		}
		return bytes.toByteArray();
	}

	// the detector hands a file of format 2.0 or newer to the TuxGuitar reader, so a too-new file gets "please upgrade"
	// rather than "unsupported"; older versions belong to the readers of older formats
	@Test
	public void theDetectorRecognisesFormat20AndEveryNewerMajorVersion() throws IOException {
		StringJoiner detected = new StringJoiner(" ");
		for (int major = 1; major <= 4; major++) {
			byte[] file = zip("TuxGuitar_file_format " + major + ".0", "version.txt", "content.xml");
			detected.add(major + ":" + (new TGFileFormatDetectorImpl().getFileFormat(new ByteArrayInputStream(file)) == TGStream.TG_FORMAT));
		}

		assertEquals("1:false 2:true 3:true 4:true", detected.toString());
	}

	// without a take codec there is nothing to write a take with
	@Test
	public void aSongWithAnAudioChannelCannotBeWrittenWithoutATakeCodec() {
		assertThrows(TGFileFormatException.class, () -> write(this.song, null));
	}

	// a file of the entries named, each holding the version's text
	private static byte[] zip(String version, String... names) throws IOException {
		Map<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
		for (String name : names) {
			entries.put(name, version.getBytes(StandardCharsets.UTF_8));
		}
		return rezip(entries);
	}
}
