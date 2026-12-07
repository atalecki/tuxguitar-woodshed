package app.tuxguitar.audio.features;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import app.tuxguitar.practice.history.TGPractisedMeasure;
import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.song.models.TGSong;

/**
 * The practice history in a scenario (README, Practice history): TuxGuitar's own folder is a temporary one, made when
 * the first entry is kept and removed after the scenario; the song's history is read and added to as the app does,
 * through TuxGuitar's practice journal (TGPracticeJournal, given that folder as its store before the scenario's first
 * step: under the id the song carries, else its file's place), which a scored take, a session and a recording add to
 * by themselves. The files of a scenario are kept by name, each at its place under one folder, and the song's file is
 * the one saved or opened last (none for a song never saved).
 * Cucumber makes one per scenario and gives it to every step class that takes it.
 */
public class History {

	static final ZoneId ZONE = ZoneId.systemDefault();
	// where the scenario's files are
	private static final URI FILES = URI.create("file:///songs/");
	// what "Scores so far" were scored with (README, Scored measure)
	private static final int TEMPO = 100;
	private static final String PRESET = "Normal";
	private final AudioWorld world;
	private Path folder;
	private final Map<String, byte[]> files = new HashMap<String, byte[]>();
	private URI location;
	// when the next of the scores so far is scored: a second after the one before, the last one an hour ago at most
	private long clock = System.currentTimeMillis() - 3600_000L;

	public History(AudioWorld world) {
		this.world = world;
	}

	// TuxGuitar keeps its practice histories in the scenario's folder from now on, and knows the song's file by the
	// scenario's
	void open() {
		this.folder = Paths.get(System.getProperty("java.io.tmpdir"), "tuxguitar-progress-" + UUID.randomUUID());
		this.journal().setStore(TGPracticeHistoryLog.inConfigDir(this.folder.toString()));
		this.journal().setPlaces(song -> this.location);
	}

	private TGPracticeJournal journal() {
		return TGPracticeJournal.getInstance(this.world.fixture().context);
	}

	// the history of the song, as the app reads it: with all that was added before
	TGPracticeHistory read() {
		try {
			return this.journal().read(this.world.song());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// the averages of the measures' last scores that count, as a session started now takes them
	TGScoreAverages averages() {
		return this.journal().averages(this.world.song());
	}

	private void add(List<TGScoredMeasure> scored, List<TGPractisedMeasure> practised) {
		this.journal().add(this.world.song(), TGPracticeHistory.of(scored, practised));
	}

	// the measure scored at each of the scores, the oldest first, each a second after the one before, from that time
	// on, against the tab the track's measure holds now
	private void score(int measure, int track, int[] scores, long from) {
		String tab = TGTabDigest.of(this.world.song()).of(track, measure);
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
		for (int i = 0; i < scores.length; i++) {
			scored.add(TGScoredMeasure.of(measure, from + i * 1000L, scores[i], TEMPO, track, tab, PRESET));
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
		if (this.folder != null && Files.exists(this.folder)) {
			try (Stream<Path> paths = Files.walk(this.folder)) {
				paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
			}
		}
	}
}
