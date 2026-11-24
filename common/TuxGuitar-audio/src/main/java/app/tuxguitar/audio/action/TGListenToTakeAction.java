package app.tuxguitar.audio.action;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGAudition;
import app.tuxguitar.audio.TGLiveDevice;
import app.tuxguitar.audio.TGLiveListening;
import app.tuxguitar.audio.TGTakeListening;
import app.tuxguitar.audio.TGTakeSpan;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Listens to a take of the track (its number, TGChooseTakeAction.ATTRIBUTE_TAKE), alone (ATTRIBUTE_ALONE true) or with
 * the song (README, Scoring: listening to a take): the song plays the take's measures, from the first's start to the
 * last's end, wherever the caret is, the take over the others (TGAudition, held by TGTakeListening while it plays). It
 * is no edit: no undo step, the song not modified. Refused (no success) while recording, or without that take.
 *
 * On the live audio device the app's player plays it (TGLiveListening) and the action returns at once; offline it is
 * played as TGPlayAction plays (up to the context's stop sample, if any: I stopped there), what it sounded left in the
 * context as ATTRIBUTE_RENDER, and listening has ended when the action returns.
 */
public class TGListenToTakeAction extends TGPlayAction {

	public static final String NAME = "action.audio.take.listen";

	// true: alone; else with the song
	public static final String ATTRIBUTE_ALONE = "alone";

	public TGListenToTakeAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGTrack track = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK);
		TGTakeSpan span = TGTakes.span(track, context.<Integer>getAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE));
		if (span != null && !this.session().isRecording()) {
			TGTakeListening.getInstance(getContext()).start(TGAudition.of(track, span, Boolean.TRUE.equals(context.getAttribute(ATTRIBUTE_ALONE))), this.player(context));
			context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
		}
	}

	private TGAudioSession session() {
		return TGAudioSession.getInstance(getContext());
	}

	// live, the app's player; else an offline render
	private TGTakeListening.Player player(TGActionContext context) {
		return (this.session().getDevice() instanceof TGLiveDevice ? TGLiveListening.getInstance(getContext()) : new Offline(context));
	}

	// what plays: the measures of the take listened to, once, after the Count In when it is on
	protected TGTimeline timeline(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		TGAudition audition = this.session().getAudition();
		TGMeasureHeader last = song.getMeasureHeader(audition.getLastMeasure() - 1);
		return songTime(getContext(), song, song.getMeasureHeader(audition.getFirstMeasure() - 1).getStart(), last.getStart() + last.getLength(), 1);
	}

	// listening offline: the take's measures rendered at once, as TGPlayAction plays, then listening is told it has stopped
	private final class Offline implements TGTakeListening.Player {
		private final TGActionContext context;

		Offline(TGActionContext context) {
			this.context = context;
		}

		public boolean isPlaying() {
			return false;
		}

		public void play(TGAudition audition) {
			TGListenToTakeAction.super.processAction(this.context);
			TGTakeListening.getInstance(getContext()).stopped();
		}

		public void stop() {
		}

		public void restore() {
		}
	}
}
