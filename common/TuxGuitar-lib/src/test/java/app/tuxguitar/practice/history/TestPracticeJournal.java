package app.tuxguitar.practice.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGPracticeSink;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * The practice histories as TuxGuitar keeps them while it runs (TGPracticeJournal): nothing is kept until it is given
 * a store; entries are handed over to a thread of its own, and reading sees all that was handed over before; a song is
 * known by its file's place as the app tells it; a practised measure is of the day the clock reads when it is told;
 * a store that fails loses the entries, and weighs nothing, without stopping anything.
 */
public class TestPracticeJournal {

	private static final URI LICKS = URI.create("file:///songs/licks.gp5");

	private final TGContext context = new TGContext();
	private final TGPracticeJournal journal = TGPracticeJournal.getInstance(context);
	private final MemoryHistoryStore store = new MemoryHistoryStore();
	private final TGSong song = new TGSongManager().newSong();

	private static Clock on(String day) {
		return Clock.fixed(Instant.parse(day + "T12:00:00Z"), ZoneOffset.UTC);
	}

	private String scores() throws IOException {
		return journal.read(song).scores(1).toString();
	}

	@Test
	public void thereIsOneJournalPerTuxGuitar() {
		assertSame(journal, TGPracticeJournal.getInstance(context));
		assertNotEquals(journal, TGPracticeJournal.getInstance(new TGContext()));
	}

	@Test
	public void untilItIsGivenAStoreNothingIsKeptAndTheSongGetsNoId() throws IOException {
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		journal.sink(song).practised(1, 100, 2000);

		assertTrue(journal.read(song).isEmpty());
		assertNull(song.getProgressId());
	}

	@Test
	public void whatIsAddedIsReadAndTheSongCarriesItsIdFromThenOn() throws IOException {
		journal.setStore(store);

		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));

		assertEquals("[" + HistoryEntries.scored(1, 1000, 80) + "]", scores());
		assertEquals("[" + song.getProgressId() + "]", store.kept.keySet().toString());
	}

	@Test
	public void addingNothingKeepsNothing() throws IOException {
		journal.setStore(store);

		journal.add(song, TGPracticeHistory.EMPTY);

		assertTrue(journal.read(song).isEmpty());
		assertNull(song.getProgressId());
		assertEquals("[]", store.threads.toString());
	}

	@Test
	public void aSongIsKnownByWhereTheAppSaysItsFileIs() throws IOException {
		journal.setStore(store);
		journal.setPlaces(asked -> (asked == song ? LICKS : null));

		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		journal.read(song);

		assertEquals(TGProgressIds.find(new TGSongManager().newSong(), LICKS).get(), song.getProgressId());
		assertTrue(journal.read(new TGSongManager().newSong()).isEmpty());
	}

	@Test
	public void aMeasureToldToASongsSinkIsPractisedOnTheDayItIsTold() throws IOException {
		journal.setStore(store);
		journal.setClock(on("2026-03-01"));
		journal.sink(song).practised(2, 80, 2500);
		journal.setClock(on("2026-03-02"));
		journal.sink(song).practised(2, 80, 2500);

		assertEquals("[" + HistoryEntries.practised(2, "2026-03-01", 80, 2500) + ", " + HistoryEntries.practised(2, "2026-03-02", 80, 2500) + "]",
			journal.read(song).getPractised().toString());
	}

	// a session's sink knows its song by the file it had when the session started
	@Test
	public void aSinkKeepsThePlaceItsSongHadWhenItWasMade() throws IOException {
		journal.setStore(store);
		journal.setPlaces(asked -> LICKS);
		TGPracticeSink sink = journal.sink(song);
		journal.setPlaces(asked -> URI.create("file:///elsewhere/licks.tg"));

		sink.practised(2, 80, 2500);
		journal.read(song);

		assertEquals(TGProgressIds.find(new TGSongManager().newSong(), LICKS).get(), song.getProgressId());
	}

	// what tells the measures (the player's thread) does not wait for the store: the store is still adding the first
	// entry when the second is handed over, and both are kept, in order, by the journal's own thread
	@Test
	public void entriesAreHandedOverToTheJournalsOwnThread() throws Exception {
		CountDownLatch adding = new CountDownLatch(1);
		CountDownLatch handedOver = new CountDownLatch(1);
		journal.setStore(new TGPracticeHistoryStore() {
			public TGPracticeHistory read(String id) throws IOException {
				return store.read(id);
			}

			public void add(String id, TGPracticeHistory entries) throws IOException {
				adding.countDown();
				try {
					handedOver.await(10, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					throw new IOException(e);
				}
				store.add(id, entries);
			}
		});

		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		assertTrue(adding.await(10, TimeUnit.SECONDS));
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 2000, 90)));
		assertEquals("[]", store.threads.toString());
		handedOver.countDown();

		assertEquals("[" + HistoryEntries.scored(1, 2000, 90) + ", " + HistoryEntries.scored(1, 1000, 80) + "]", scores());
		assertEquals("[practice history, practice history]", store.threads.toString());
		assertEquals(1, store.kept.size());
	}

	@Test
	public void entriesAStoreCannotKeepAreLostAndTheNextAreKept() throws IOException {
		journal.setStore(store);
		store.failing = 1;

		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 2000, 90)));

		assertEquals("[" + HistoryEntries.scored(1, 2000, 90) + "]", scores());
	}

	// an entry no store takes (the song carries what is no id) is lost the same way
	@Test
	public void entriesAStoreRefusesAreLostAndTheNextAreKept() throws IOException {
		journal.setStore(new TGPracticeHistoryStore() {
			public TGPracticeHistory read(String id) throws IOException {
				return store.read(id);
			}

			public void add(String id, TGPracticeHistory entries) throws IOException {
				if (entries.getScored().get(0).getScore() == 80) {
					throw new IllegalArgumentException("refused");
				}
				store.add(id, entries);
			}
		});

		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 2000, 90)));

		assertEquals("[" + HistoryEntries.scored(1, 2000, 90) + "]", scores());
	}

	@Test
	public void aHistoryThatCannotBeReadSaysSo() throws IOException {
		journal.setStore(store);
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		journal.read(song);
		store.failing = 1;

		IOException failed = assertThrows(IOException.class, () -> journal.read(song));

		assertEquals("the folder is gone", failed.getMessage());
		assertEquals("[" + HistoryEntries.scored(1, 1000, 80) + "]", scores());
	}

	// a store that takes its time over each add
	private TGPracticeHistoryStore slow() {
		return new TGPracticeHistoryStore() {
			public TGPracticeHistory read(String id) throws IOException {
				return store.read(id);
			}

			public void add(String id, TGPracticeHistory entries) throws IOException {
				try {
					Thread.sleep(300);
				} catch (InterruptedException e) {
					throw new IOException(e);
				}
				store.add(id, entries);
			}
		};
	}

	// before TuxGuitar ends: all that was handed over is in the store once draining returns
	@Test
	public void drainingWaitsUntilAllThatWasHandedOverIsKept() {
		journal.setStore(slow());
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));

		journal.drain();

		assertEquals("[" + HistoryEntries.scored(1, 1000, 80) + "]", store.kept.get(song.getProgressId()).scores(1).toString());
	}

	// TuxGuitar ends all the same: a drain interrupted gives up without an error, and stays interrupted
	@Test
	public void aDrainInterruptedGivesUpAndStaysInterrupted() {
		journal.setStore(slow());
		journal.add(song, HistoryEntries.scores(HistoryEntries.scored(1, 1000, 80)));
		Thread.currentThread().interrupt();

		journal.drain();

		assertTrue(store.kept.isEmpty());
		assertTrue(Thread.interrupted());
	}

	@Test
	public void aReadInterruptedSaysSoAndStaysInterrupted() {
		journal.setStore(store);
		Thread.currentThread().interrupt();

		assertThrows(InterruptedIOException.class, () -> journal.read(song));
		assertTrue(Thread.interrupted());
	}

	// the averages a session weighs by: of the scores whose tab is still what the song's tab track holds
	@Test
	public void theAveragesAreOfTheScoresWhoseTabIsWhatTheSongHoldsNow() {
		journal.setStore(store);
		String tab = TGTabDigest.of(song).of(1, 1);
		journal.add(song, TGPracticeHistory.of(List.of(TGScoredMeasure.of(1, 1000, 60, 100, 1, tab, "Normal"), TGScoredMeasure.of(1, 2000, 80, 100, 1, tab, "Normal"),
			TGScoredMeasure.of(1, 3000, 10, 100, 1, "another tab", "Normal"), TGScoredMeasure.of(1, 4000, 10, 100, 2, tab, "Normal")), List.of()));

		assertEquals(OptionalDouble.of(70), journal.averages(song).of(1, 3));
		assertEquals(OptionalDouble.empty(), journal.averages(song).of(2, 3));
	}

	@Test
	public void aHistoryThatCannotBeReadWeighsNothing() throws IOException {
		journal.setStore(store);
		String tab = TGTabDigest.of(song).of(1, 1);
		journal.add(song, TGPracticeHistory.of(List.of(TGScoredMeasure.of(1, 1000, 60, 100, 1, tab, "Normal")), List.of()));
		journal.read(song);
		store.failing = 1;

		assertSame(TGScoreAverages.NONE, journal.averages(song));
		assertEquals(OptionalDouble.of(60), journal.averages(song).of(1, 3));
	}
}
