package app.tuxguitar.audio;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Listening to a take (README, Scoring: listening to a take), from start to end: it holds the session's audition only
 * while the player plays it, so it cannot outlast what plays. Listening starts at once when nothing plays; while
 * something plays (the song, or another take) that is stopped first and listening starts once the player says it has
 * stopped. The player stopping for any reason (Stop, Pause, the end) ends listening, the audition cleared and the
 * player as it was; Stop ends it at once. Ending it again, or with nothing listened to, changes nothing; a stop the
 * player tells while it plays again (told late) is passed over. One writer: every call comes on the thread the app's
 * actions run on (the player's stop is handed there), so nothing is shared with another writer. One per context.
 */
public final class TGTakeListening {

	/** What listening plays on: the app's player, or an offline render. */
	public interface Player {

		boolean isPlaying();

		// plays the audition's measures, from the start of the first to the end of the last; once it has played them (or
		// is stopped), the listening is told (stopped)
		void play(TGAudition audition);

		// stops what plays; the listening is told once it has stopped
		void stop();

		// undoes what playing an audition set on the player
		void restore();
	}

	private final TGAudioSession session;
	private final List<Runnable> watchers = new CopyOnWriteArrayList<Runnable>();
	private Player player;
	// the audition asked for while something played, to start once it has stopped
	private TGAudition waiting = TGAudition.NONE;

	private TGTakeListening(TGAudioSession session) {
		this.session = session;
	}

	public static TGTakeListening getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTakeListening.class.getName(), created -> new TGTakeListening(TGAudioSession.getInstance(created)));
	}

	// told each time listening starts or ends
	public void addWatcher(Runnable watcher) {
		this.watchers.add(watcher);
	}

	public void removeWatcher(Runnable watcher) {
		this.watchers.remove(watcher);
	}

	public boolean isListening() {
		return this.session.getAudition() != TGAudition.NONE;
	}

	// listens to the audition on the player: at once when it plays nothing; else what plays stops first
	public void start(TGAudition audition, Player player) {
		this.player = player;
		this.waiting = audition;
		if (player.isPlaying()) {
			player.stop();
		} else {
			this.stopped();
		}
	}

	// Stop: what is listened to stops, and listening ends now; none waits to start
	public void stop() {
		this.waiting = TGAudition.NONE;
		if (this.isListening()) {
			this.player.stop();
			this.end();
		}
	}

	// the player stopped: listening ends, and the audition waiting starts; nothing while the player plays again
	public void stopped() {
		if (this.player != null && !this.player.isPlaying()) {
			this.end();
			this.begin();
		}
	}

	private void begin() {
		TGAudition audition = this.waiting;
		this.waiting = TGAudition.NONE;
		if (audition != TGAudition.NONE) {
			this.session.setAudition(audition);
			this.told();
			this.player.play(audition);
		}
	}

	private void end() {
		if (this.isListening()) {
			this.session.setAudition(TGAudition.NONE);
			this.player.restore();
			this.told();
		}
	}

	private void told() {
		this.watchers.forEach(Runnable::run);
	}
}
