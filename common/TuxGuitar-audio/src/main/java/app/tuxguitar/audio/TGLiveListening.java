package app.tuxguitar.audio;

import java.util.Iterator;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerEvent;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Listening on the app's player, live: the take's measures are played as a selection is (from the first measure's start
 * to the last measure's end, then the player stops); alone, the song's other tracks are muted in the sequence (the
 * audio tracks' takes are silenced by TGLiveTakes, which reads the audition). Restoring clears the selection and gives the
 * sequence the song's mute and solo again. The player's stop, for whatever reason, is handed to the listening on the
 * thread the app's actions run on (TGSynchronizer). One per context, listening to the player once made.
 */
public final class TGLiveListening implements TGTakeListening.Player, TGEventListener {

	private final TGContext context;

	private TGLiveListening(TGContext context) {
		this.context = context;
		MidiPlayer.getInstance(context).addListener(this);
	}

	public static TGLiveListening getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGLiveListening.class.getName(), TGLiveListening::new);
	}

	private MidiPlayer player() {
		return MidiPlayer.getInstance(this.context);
	}

	public boolean isPlaying() {
		return this.player().isRunning();
	}

	public void play(TGAudition audition) {
		MidiPlayer player = this.player();
		player.setSelection(this.beat(audition, audition.getFirstMeasure()), this.beat(audition, audition.getLastMeasure()));
		player.getMode().reset();
		try {
			player.play();
		} catch (MidiPlayerException e) {
			throw new IllegalStateException(e);
		}
		this.silence(audition);
	}

	// a beat of the measure of that number on the take's track: the player reads only its measure
	private TGBeat beat(TGAudition audition, int measure) {
		TGBeat beat = TGDocumentManager.getInstance(this.context).getSongManager().getFactory().newBeat();
		beat.setMeasure(audition.getTrack().getMeasure(measure - 1));
		return beat;
	}

	// each track of the song muted in the sequence unless listening hears it (alone, every track but the take's)
	private void silence(TGAudition audition) {
		Iterator<TGTrack> tracks = TGDocumentManager.getInstance(this.context).getSong().getTracks();
		tracks.forEachRemaining(track -> this.mute(track.getNumber(), !audition.hears(track, !track.isMute())));
	}

	private void mute(int track, boolean mute) {
		try {
			this.player().getSequencer().setMute(track, mute);
		} catch (MidiPlayerException e) {
			throw new IllegalStateException(e);
		}
	}

	public void stop() {
		this.player().reset();
	}

	public void restore() {
		this.player().setSelection(null, null);
		this.player().updateTracks();
	}

	// the player stopped: told to the listening where the app's actions run
	public void processEvent(TGEvent event) {
		if (Integer.valueOf(MidiPlayerEvent.NOTIFY_STOPPED).equals(event.getAttribute(MidiPlayerEvent.PROPERTY_NOTIFICATION_TYPE))) {
			TGSynchronizer.getInstance(this.context).executeLater(TGTakeListening.getInstance(this.context)::stopped);
		}
	}
}
