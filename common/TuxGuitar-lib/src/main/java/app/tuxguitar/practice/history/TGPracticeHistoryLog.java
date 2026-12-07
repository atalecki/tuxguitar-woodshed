package app.tuxguitar.practice.history;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;

/**
 * The practice histories kept as logs in a folder: one text file per song id, "<id>.log", a line per entry
 * (TGHistoryLines), only ever added to. Entries are added in one write that starts on a new line, so a line torn by a
 * crash spoils itself alone; one at a time (a session's measures and a take's scores may come from two threads).
 * Reading parses the log again each time: what is read is what the file holds.
 */
public final class TGPracticeHistoryLog implements TGPracticeHistoryStore {

	private static final String FOLDER = "progress";
	private static final String EXTENSION = ".log";
	private static final String LINE_END = "\n";
	private static final String ANY_LINE_END = "\\R";

	private final Path folder;

	// the store on that folder, made when the first entries are added
	public TGPracticeHistoryLog(Path folder) {
		this.folder = folder;
	}

	// the store TuxGuitar keeps the histories in: the folder "progress" of the user's configuration folder given
	// (TGUserFileUtils.PATH_USER_CONFIG)
	public static TGPracticeHistoryLog inConfigDir(String configDir) {
		return new TGPracticeHistoryLog(Paths.get(configDir, FOLDER));
	}

	public TGPracticeHistory read(String id) throws IOException {
		Path log = this.log(id);
		if (!Files.exists(log)) {
			return TGPracticeHistory.EMPTY;
		}
		// bytes that are no text read as a damaged line, not as a failure
		return TGHistoryLines.read(Arrays.asList(new String(Files.readAllBytes(log), StandardCharsets.UTF_8).split(ANY_LINE_END)));
	}

	public synchronized void add(String id, TGPracticeHistory entries) throws IOException {
		Path log = this.log(id);
		List<String> lines = TGHistoryLines.write(entries);
		if (!lines.isEmpty()) {
			Files.createDirectories(this.folder);
			String text = LINE_END + String.join(LINE_END, lines) + LINE_END;
			Files.write(log, text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
	}

	// the log of the song with that id; refuses a text that is no id
	private Path log(String id) {
		if (!TGProgressIds.isId(id)) {
			throw new IllegalArgumentException("No practice id: " + id);
		}
		return this.folder.resolve(id + EXTENSION);
	}
}
