package app.tuxguitar.audio.features;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import app.tuxguitar.practice.history.TGPractisedMeasure;
import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.history.TGSongHistory;
import app.tuxguitar.practice.history.TGTabDigests;
import app.tuxguitar.song.models.TGSong;

/**
 * The practice history in a scenario (README, Practice history): TuxGuitar's own folder is a temporary one, made when
 * the first entry is kept and removed after the scenario; the song's history is read and added to as the app does
 * (TGSongHistory: under the id the song carries, else its file's place). The files of a scenario are kept by name,
 * each at its place under one folder, and the song's file is the one saved or opened last (none for a song never saved).
 * Cucumber makes one per scenario and gives it to every step class that takes it.
 */
public class History {

	static final ZoneId ZONE = ZoneId.systemDefault();
	// where the scenario's files are
	private static final URI FILES = URI.create("file:///songs/");
	// what "Scores so far" were scored with (README, Scored measure)
	private static final int TEMPO = 100;
	private static final String PRESET = "Normal";
	// until the tab's own digest is read (the scenarios on a tab changed since are planned): every measure's tab is
	// what it was when the scenario's scores were scored
	private static final String TAB = "as scored";
	private static final TGTabDigests UNCHANGED = (tabTrack, measure) -> TAB;

	private final AudioWorld world;
	private Path folder;
	private final Map<String, byte[]> files = new HashMap<String, byte[]>();
	private URI location;
	// when the next of the scores so far is scored: a second after the one before, the last one an hour ago at most
	private long clock = System.currentTimeMillis() - 3600_000L;

	public History(AudioWorld world) {
		this.world = world;
	}

	/** What reads or adds to a history, which may fail as files do. */
	interface Kept<T> {
		T get(TGSongHistory histories) throws IOException;
	}

	// what the reading gives of the histories in TuxGuitar's own folder
	private <T> T kept(Kept<T> reading) {
		try {
			if (this.folder == null) {
				this.folder = Files.createTempDirectory("tuxguitar-progress");
			}
			return reading.get(new TGSongHistory(new TGPracticeHistoryLog(this.folder.resolve("progress"))));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// the history of the song, as the app reads it
	TGPracticeHistory read() {
		return this.kept(histories -> histories.read(this.world.song(), this.location));
	}

	// the averages of the measures' last scores that count, as a session started now takes them
	TGScoreAverages averages() {
		return this.read().averages(UNCHANGED);
	}

	private void add(List<TGScoredMeasure> scored, List<TGPractisedMeasure> practised) {
		this.kept(histories -> {
			histories.add(this.world.song(), this.location, TGPracticeHistory.of(scored, practised));
			return null;
		});
	}

	// the measure scored at each of the scores, the oldest first, each a second after the one before, from that time on
	private void score(int measure, int track, int[] scores, long from) {
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
		for (int i = 0; i < scores.length; i++) {
			scored.add(TGScoredMeasure.of(measure, from + i * 1000L, scores[i], TEMPO, track, TAB, PRESET));
		}
		this.add(scored, Collections.emptyList());
	}

	// scores so far, scored today
	void score(int measure, int track, int[] scores) {
		this.score(measure, track, scores, this.clock);
		this.clock += scores.length * 1000L;
	}

	// scores so far, scored on the day, from noon on
	void score(LocalDate day, int measure, int[] scores) {
		this.score(measure, 1, scores, day.atTime(12, 0).atZone(ZONE).toInstant().toEpochMilli());
	}

	void practise(LocalDate day, int measure, int seconds, int tempoPercent) {
		this.add(Collections.emptyList(), List.of(TGPractisedMeasure.of(measure, day, tempoPercent, seconds * 1000L)));
	}

	private static URI place(String name) {
		return FILES.resolve(name);
	}

	// the song is the file of that name from now on, the file what the song is saved as
	void save(String name, byte[] file) {
		this.files.put(name, file);
		this.location = place(name);
	}

	void move(String from, String to) {
		this.files.put(to, this.files.remove(from));
	}

	// opens the file of that name: the song is the one read, from that place
	void open(String name) {
		this.world.open(this.files.get(name));
		this.location = place(name);
	}

	// a new song, never saved, is the document's
	void newSong() {
		TGSong song = this.world.fixture().songManager.newSong();
		TGDocumentManager.getInstance(this.world.fixture().context).setSong(song);
		this.world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, song);
		this.location = null;
	}

	// removes TuxGuitar's own folder of the scenario
	void remove() throws IOException {
		if (this.folder != null) {
			try (Stream<Path> paths = Files.walk(this.folder)) {
				paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
			}
		}
	}
}
