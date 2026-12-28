package app.tuxguitar.practice.history;

import static app.tuxguitar.practice.history.HistoryEntries.practised;
import static app.tuxguitar.practice.history.HistoryEntries.scored;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The practice histories kept as logs in a folder, one file per song id, a line per entry, only ever added to: what is
 * added is read back, by another store on the folder too; a song without a log has the empty history; a damaged line
 * is left out and the others read; a line torn by a crash does not spoil the next one added.
 */
public class TestPracticeHistoryLog {

	private static final TGPracticeHistory ENTRIES = TGPracticeHistory.of(List.of(TGScoredMeasure.of(2, 1000L, 58, 80, 3, "0a1b", "Normal"), scored(3, 2000L, 70)),
		List.of(practised(2, "2026-03-01", 80, 2500L)));
	private static final String READ = "[m2 58 at 80%, track 3, Normal, tab 0a1b, when 1000, m3 70 at 100%, track 1, Normal, tab tab, when 2000] "
		+ "[m2 2500 ms at 80% on 2026-03-01]";

	@TempDir
	Path folder;

	private static String read(TGPracticeHistory history) {
		return history.getScored() + " " + history.getPractised();
	}

	private TGPracticeHistoryStore store() {
		return new TGPracticeHistoryLog(this.folder.resolve("progress"));
	}

	private Path log(String id) {
		return this.folder.resolve("progress").resolve(id + ".log");
	}

	private void write(String id, String text) throws IOException {
		Files.createDirectories(this.folder.resolve("progress"));
		Files.write(log(id), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	@Test
	public void aSongWithoutALogHasTheEmptyHistory() throws IOException {
		assertEquals("[] []", read(store().read("song-1")));
		assertFalse(Files.exists(this.folder.resolve("progress")));
	}

	@Test
	public void whatIsAddedIsReadBackByAnotherStoreOnTheFolder() throws IOException {
		store().add("song-1", ENTRIES);

		assertEquals(READ, read(store().read("song-1")));
	}

	@Test
	public void eachSongHasItsOwnLog() throws IOException {
		store().add("song-1", ENTRIES);
		store().add("song-2", HistoryEntries.scores(scored(5, 1L, 10)));

		assertEquals(READ + " / [m5 10 at 100%, track 1, Normal, tab tab, when 1] [] / [] []",
			read(store().read("song-1")) + " / " + read(store().read("song-2")) + " / " + read(store().read("song-3")));
	}

	// adding is all a store does to a log: what was there stays, a scored measure added again counts once, practice adds up
	@Test
	public void addingAgainKeepsWhatWasThere() throws IOException {
		store().add("song-1", ENTRIES);
		store().add("song-1", TGPracticeHistory.of(List.of(scored(3, 2000L, 70), scored(3, 3000L, 90)), List.of(practised(2, "2026-03-01", 80, 500L))));

		assertEquals("[m2 58 at 80%, track 3, Normal, tab 0a1b, when 1000, m3 70 at 100%, track 1, Normal, tab tab, when 2000, "
			+ "m3 90 at 100%, track 1, Normal, tab tab, when 3000] [m2 3000 ms at 80% on 2026-03-01]", read(store().read("song-1")));
	}

	@Test
	public void addingNothingMakesNoLog() throws IOException {
		store().add("song-1", TGPracticeHistory.EMPTY);

		assertFalse(Files.exists(log("song-1")));
	}

	@Test
	public void theLogIsOneLinePerEntryItsPartsApartByTabs() throws IOException {
		store().add("song-1", ENTRIES);

		assertEquals(List.of("", "S\t1000\t2\t3\t58\t80\t0a1b\tNormal", "S\t2000\t3\t1\t70\t100\ttab\tNormal", "P\t2026-03-01\t2\t80\t2500"),
			Files.readAllLines(log("song-1"), StandardCharsets.UTF_8));
	}

	// an empty tab digest (a measure scored with nothing to compare) is kept as it is
	@Test
	public void anEmptyTextIsReadBack() throws IOException {
		store().add("song-1", HistoryEntries.scores(TGScoredMeasure.of(2, 1000L, 58, 80, 3, "", "")));

		assertEquals("[m2 58 at 80%, track 3, , tab , when 1000] []", read(store().read("song-1")));
	}

	@Test
	public void aDamagedLineIsLeftOutAndTheOthersRead() throws IOException {
		write("song-1", String.join("\n", "S\t1000\t2\t3\t58\t80\t0a1b\tNormal", "garbage", "S\t1000\t2\t3\t58\t80\t0a1b", "S\t1000\t2\t3\t58\t80\t0a1b\tNormal\textra",
			"S\tsoon\t2\t3\t58\t80\t0a1b\tNormal", "S\t1000\t2\t3\t158\t80\t0a1b\tNormal", "X\t1000\t2\t3\t58\t80\t0a1b\tNormal", "", "P\t2026-03-01\t2\t80",
			"P\t2026-03-01\t2\t80\t2500\textra", "P\tyesterday\t2\t80\t2500", "P\t2026-03-01\t2\t80\tlong", "P\t2026-03-01\t0\t80\t2500", "X\t2026-03-01\t2\t80\t2500",
			"P\t2026-03-01\t2\t80\t2500", "S\t2000\t3\t1\t70\t100\ttab\tNormal") + "\n");

		assertEquals(READ, read(store().read("song-1")));
	}

	// bytes that are no text, and the line ends of another system, do not stop the log being read
	@Test
	public void aLogWithBytesThatAreNoTextIsStillRead() throws IOException {
		write("song-1", "S\t1000\t2\t3\t58\t80\t0a1b\tNormal\r\n");
		Files.write(log("song-1"), new byte[] {(byte) 0xff, (byte) 0xfe, '\n'}, StandardOpenOption.APPEND);
		write("song-1", "S\t2000\t3\t1\t70\t100\ttab\tNormal\r\nP\t2026-03-01\t2\t80\t2500\r\n");

		assertEquals(READ, read(store().read("song-1")));
	}

	// a crash while a line was written leaves its start: the next entries added start on a line of their own
	@Test
	public void aLineTornByACrashDoesNotSpoilTheNextAdded() throws IOException {
		write("song-1", "\nS\t1000\t2\t3\t58\t80\t0a1b\tNormal\nS\t2000\t3\t1\t7");

		store().add("song-1", HistoryEntries.scores(scored(3, 3000L, 90)));

		assertEquals("[m2 58 at 80%, track 3, Normal, tab 0a1b, when 1000, m3 90 at 100%, track 1, Normal, tab tab, when 3000] []", read(store().read("song-1")));
	}

	// an id names a file: only letters, digits and hyphens, up to 64 of them
	@Test
	public void aTextThatIsNoIdNamesNoLog() {
		for (String text : new String[] {"", "../song", "a/b", "a\\b", "a.b", "a b", "é", HistoryEntries.times("a", 65)}) {
			assertThrows(IllegalArgumentException.class, () -> store().read(text), text);
			assertThrows(IllegalArgumentException.class, () -> store().add(text, ENTRIES), text);
		}
		assertFalse(Files.exists(this.folder.resolve("progress")));
	}

	@Test
	public void anIdOfLettersDigitsAndHyphensNamesALog() throws IOException {
		String longest = HistoryEntries.times("aZ09-", 12) + "abcd";

		store().add(longest, ENTRIES);

		assertEquals(READ, read(store().read(longest)));
		assertEquals(Collections.emptyList(), store().read("a").getScored());
	}

	// what the app keeps the histories in: the folder "progress" of the configuration folder it gives
	@Test
	public void theStoreOfAConfigurationFolderIsItsProgressFolder() throws IOException {
		TGPracticeHistoryLog.inConfigDir(this.folder.toString()).add("song-1", HistoryEntries.scores(HistoryEntries.scored(2, 1000, 58)));

		assertTrue(Files.exists(this.log("song-1")));
		assertEquals("[" + HistoryEntries.scored(2, 1000, 58) + "]", this.store().read("song-1").getScored().toString());
	}
}
