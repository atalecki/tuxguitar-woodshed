package app.tuxguitar.practice.history;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collections;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import app.tuxguitar.practice.TGPracticeSink;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * The practice histories as TuxGuitar keeps them while it runs, one per TuxGuitar: what a scored take, a practice
 * session and a recording add to a song's history, and what a session and Progress read of it. It keeps them in the
 * store it is given (setStore): until then, as in tests and exports, nothing is kept and every history reads empty, so
 * nothing reaches the user's folder unless the app says where it is. It asks where a song's file is (setPlaces: nowhere,
 * until the app tells) and what day it is (setClock).
 *
 * Entries are handed over: add and a sink return at once, on any thread (the player's tells the measures of a session),
 * and one thread of the journal's own does everything with the store, in the order handed over, the song's id decided
 * there too (TGSongHistory). So the store has one user, and reading waits its turn: it sees all that was handed over
 * before it. Entries that cannot be kept are lost with a warning in the log; they never stop what plays.
 */
public final class TGPracticeJournal {

	private static final TGLog LOG = TGLog.get(TGPracticeJournal.class);
	private static final String THREAD = "practice history";

	// one thread at most, ended when idle; not a daemon, so what was handed over is kept before TuxGuitar ends
	private final ExecutorService keeper = new ThreadPoolExecutor(0, 1, 1, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), work -> new Thread(work, THREAD));
	// null: nothing is kept
	private volatile TGSongHistory histories;
	private volatile Function<TGSong, URI> places = song -> null;
	private volatile Clock clock = Clock.systemDefaultZone();

	private TGPracticeJournal() {
	}

	public static TGPracticeJournal getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGPracticeJournal.class.getName(), unused -> new TGPracticeJournal());
	}

	// where the histories are kept from now on
	public void setStore(TGPracticeHistoryStore store) {
		this.histories = new TGSongHistory(store);
	}

	// where a song's file is (null: it has none), asked on the thread that reads or adds
	public void setPlaces(Function<TGSong, URI> places) {
		this.places = places;
	}

	// what tells the day a measure is practised on
	public void setClock(Clock clock) {
		this.clock = clock;
	}

	// the song's history, with all that was handed over before; the empty one while nothing is kept
	public TGPracticeHistory read(TGSong song) throws IOException {
		TGSongHistory kept = this.histories;
		if (kept == null) {
			return TGPracticeHistory.EMPTY;
		}
		URI place = this.places.apply(song);
		return await(this.keeper.submit(() -> kept.read(song, place)));
	}

	private static TGPracticeHistory await(Future<TGPracticeHistory> read) throws IOException {
		try {
			return read.get();
		} catch (ExecutionException failed) {
			throw new IOException(failed.getCause().getMessage(), failed.getCause());
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new InterruptedIOException("the practice history was not read");
		}
	}

	// the averages a session started now weighs the song's measures by, and Progress colours them by: of each measure's
	// last scores whose tab is still what it was. A history that cannot be read weighs nothing, with a warning in the log
	public TGScoreAverages averages(TGSong song) {
		try {
			return this.read(song).averages(TGTabDigest.of(song));
		} catch (IOException failed) {
			LOG.warn("the practice history was not read, no measure is weighed by its scores: " + failed.getMessage(), failed);
			return TGScoreAverages.NONE;
		}
	}

	// waits until all that was handed over before is kept (or lost, with its warning): what TuxGuitar does before it
	// ends, since ending does not wait for the journal's thread. Interrupted, it gives up with a warning in the log
	public void drain() {
		try {
			await(this.keeper.submit(() -> TGPracticeHistory.EMPTY));
		} catch (IOException failed) {
			LOG.warn("the practice history may not be whole: " + failed.getMessage(), failed);
		}
	}

	// hands the entries over to the song's history
	public void add(TGSong song, TGPracticeHistory entries) {
		this.add(song, this.places.apply(song), entries);
	}

	private void add(TGSong song, URI place, TGPracticeHistory entries) {
		TGSongHistory kept = this.histories;
		if (kept != null) {
			this.keeper.execute(() -> keep(kept, song, place, entries));
		}
	}

	private static void keep(TGSongHistory kept, TGSong song, URI place, TGPracticeHistory entries) {
		try {
			kept.add(song, place, entries);
		} catch (IOException | RuntimeException failed) {
			LOG.warn("the practice history was not added to: " + failed.getMessage(), failed);
		}
	}

	// what the song's practice is told to: each measure told is a practised measure of the day it is told on, handed
	// over to the song's history; the song's file is where it is now
	public TGPracticeSink sink(TGSong song) {
		URI place = this.places.apply(song);
		return (measure, tempoPercent, millis) -> this.add(song, place,
			TGPracticeHistory.of(Collections.emptyList(), Collections.singletonList(TGPractisedMeasure.of(measure, LocalDate.now(this.clock), tempoPercent, millis))));
	}
}
