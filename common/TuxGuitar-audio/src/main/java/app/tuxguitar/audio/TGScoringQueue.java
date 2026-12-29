package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.action.TGKeepTakeScoresAction;
import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGScoringProgress;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGScoringSettings;
import app.tuxguitar.audio.scoring.TGScoringTask;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Where takes are scored, one per TuxGuitar (README, Scoring in the background): the tasks read from the song are heard
 * and judged by the worker (headless: at once; the app: a thread of its own, one job after another), then the results
 * of the takes still on their tracks are kept where the song is edited (headless: at once; the app: its UI thread), as
 * one undo step (TGKeepTakeScoresAction). Turning scoring my takes on, and starting with the settings remembered, are
 * worked there too (the install check may download), the answer told where the song is edited. It keeps the scoring
 * progress reading, telling each watcher when it changes, and tells what shows results of the take kept last of each
 * job, and of a practice session that recorded, its summary once its takes are kept.
 */
public final class TGScoringQueue {

	private static final TGLog LOG = TGLog.get(TGScoringQueue.class);

	private final TGContext context;
	private volatile Executor worker = Runnable::run;
	private volatile Executor song = Runnable::run;
	private volatile String progress = TGScoringProgress.NONE;
	private final List<Consumer<String>> watchers = new CopyOnWriteArrayList<Consumer<String>>();
	private volatile Consumer<TGScoredTake> shown = scored -> {
	};
	private volatile Consumer<TGSessionSummary> sessionShown = summary -> {
	};

	private TGScoringQueue(TGContext context) {
		this.context = context;
	}

	public static TGScoringQueue getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGScoringQueue.class.getName(), TGScoringQueue::new);
	}

	// where takes are heard and judged
	public void setWorker(Executor worker) {
		this.worker = worker;
	}

	// where the song is edited: results are kept there, and answers told
	public void setSongThread(Executor song) {
		this.song = song;
	}

	// what shows a result: told of the take kept last of each job, where the song is edited
	public void setShown(Consumer<TGScoredTake> shown) {
		this.shown = shown;
	}

	// what shows a practice session's summary: told once its takes are kept, where the song is edited
	public void setSessionShown(Consumer<TGSessionSummary> sessionShown) {
		this.sessionShown = sessionShown;
	}

	// the session's summary is shown
	void showSession(TGSessionSummary summary) {
		this.sessionShown.accept(summary);
	}

	// runs where the song is edited (a live recording hands its passes over so, a practice session's start asks so)
	public void onSongThread(Runnable runnable) {
		this.song.execute(runnable);
	}

	public void addWatcher(Consumer<String> watcher) {
		this.watchers.add(watcher);
	}

	// the scoring progress reading
	public String getProgress() {
		return this.progress;
	}

	private void tell(String progress) {
		if (!progress.equals(this.progress)) {
			this.progress = progress;
			this.watchers.forEach(watcher -> watcher.accept(progress));
		}
	}

	// turns scoring my takes on through the install check, by the worker; then told, where the song is edited, why it
	// was refused (none: it was not)
	public void turnOn(Consumer<String> told) {
		TGTakeScoring scoring = TGTakeScoring.getInstance(this.context);
		this.worker.execute(() -> {
			String refusal = null;
			try {
				scoring.turnOn();
			} catch (TGScoringRefusal refused) {
				refusal = refused.getMessage();
			}
			String reason = refusal;
			this.song.execute(() -> told.accept(reason));
		});
	}

	// the note detector got ready through the install check, by the worker, for what needs it whether or not scoring my
	// takes is on (a practice session that records); then told, where the song is edited, that it is ready, or why it was
	// refused; its download declined, nothing is told
	public void prepareDetector(Runnable ready, Consumer<String> refused) {
		this.worker.execute(() -> {
			try {
				if (TGTakeScoring.getInstance(this.context).prepareDetector()) {
					this.song.execute(ready);
				}
			} catch (TGScoringRefusal refusal) {
				this.song.execute(() -> refused.accept(refusal.getMessage()));
			}
		});
	}

	// starts scoring with the settings remembered, by the worker (it checks the installed note detector); then told,
	// where the song is edited
	public void start(TGScoringSettings settings, Runnable told) {
		this.worker.execute(() -> {
			TGTakeScoring.getInstance(this.context).start(settings);
			this.song.execute(told);
		});
	}

	// the tasks heard and judged by the worker, then kept where the song is edited; a refusal is told as the progress
	public void submit(List<TGScoringTask> tasks) {
		this.worker.execute(() -> this.score(tasks, this::keep, refused -> {
		}));
	}

	// the tasks heard and judged by the worker, then their results given, where the song is edited, to what does with
	// them (a practice session, which keeps them apart from the song until it ends); the progress then reads nothing. A
	// refusal is told as the progress; it, or any other failure while scoring, is told failed instead, where the song is
	// edited, with its reason
	public void submit(List<TGScoringTask> tasks, Consumer<List<TGScoredTake>> scored, Consumer<String> failed) {
		this.worker.execute(() -> {
			try {
				this.score(tasks, results -> {
					scored.accept(results);
					this.tell(TGScoringProgress.NONE);
				}, refused -> this.song.execute(() -> failed.accept(refused)));
			} catch (RuntimeException broken) {
				this.song.execute(() -> failed.accept(String.valueOf(broken)));
			}
		});
	}

	// runs where the song is edited once the worker has scored everything submitted before
	public void afterScoring(Runnable then) {
		this.worker.execute(() -> this.song.execute(then));
	}

	// a refusal is told as the progress, and to the one given
	private void score(List<TGScoringTask> tasks, Consumer<List<TGScoredTake>> then, Consumer<String> refusal) {
		try {
			List<TGScoredTake> scored = TGTakeScoring.getInstance(this.context).score(tasks, (take, share) -> this.tell(TGScoringProgress.scoring(take.getNumber(), share)));
			this.song.execute(() -> then.accept(scored));
		} catch (TGScoringRefusal refused) {
			this.tell(TGScoringProgress.refused(refused.getMessage()));
			refusal.accept(refused.getMessage());
		}
	}

	// the results of the takes still on their tracks in the document's song, kept by the action on a context of its own
	// (one undo step); the progress then reads the score of the take kept last (none kept: nothing), and it is shown
	private void keep(List<TGScoredTake> scored) {
		TGDocumentManager document = TGDocumentManager.getInstance(this.context);
		TGActionContext keeping = new TGActionContext() {
		};
		keeping.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, document.getSongManager());
		keeping.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, document.getSong());
		keeping.setAttribute(TGKeepTakeScoresAction.ATTRIBUTE_SCORED, scored);
		try {
			TGActionManager.getInstance(this.context).execute(TGKeepTakeScoresAction.NAME, keeping);
		} catch (TGActionException e) {
			LOG.warn("scores not kept: " + e.getMessage());
		}
		List<TGScoredTake> kept = keeping.getAttribute(TGKeepTakeScoresAction.ATTRIBUTE_KEPT);
		this.shown(kept != null ? kept : new ArrayList<TGScoredTake>());
	}

	private void shown(List<TGScoredTake> kept) {
		TGScoredTake last = (kept.isEmpty() ? null : kept.get(kept.size() - 1));
		this.tell(last != null ? TGScoringProgress.scored(last) : TGScoringProgress.NONE);
		if (last != null) {
			this.shown.accept(last);
		}
	}
}
