package app.tuxguitar.audio;

import java.util.Arrays;

import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;

/**
 * Listening to a take (README, Scoring: listening to a take): a temporary override of what plays, held in the audio
 * session, never in the song. The take plays on its track wherever it covers, over the takes and the choice that would
 * play there, and its track sounds its takes (not its input) and is heard even muted or not soloed; alone, every other
 * track is silent; with the song, they play as usual. It plays the take's measures, from the first to the last. NONE is
 * no listening: everything as usual. Immutable.
 */
public final class TGAudition {

	public static final TGAudition NONE = new TGAudition(null, null, false, 0, 0);

	private final TGTrack track;
	private final TGTake take;
	private final boolean alone;
	private final int firstMeasure;
	private final int lastMeasure;

	private TGAudition(TGTrack track, TGTake take, boolean alone, int firstMeasure, int lastMeasure) {
		this.track = track;
		this.take = take;
		this.alone = alone;
		this.firstMeasure = firstMeasure;
		this.lastMeasure = lastMeasure;
	}

	// the take of the span on the track, alone or with the song
	public static TGAudition of(TGTrack track, TGTakeSpan span, boolean alone) {
		return new TGAudition(track, span.getTake(), alone, span.getFirstMeasure(), span.getLastMeasure());
	}

	public TGTrack getTrack() {
		return this.track;
	}

	public TGTake getTake() {
		return this.take;
	}

	public boolean isAlone() {
		return this.alone;
	}

	public int getFirstMeasure() {
		return this.firstMeasure;
	}

	public int getLastMeasure() {
		return this.lastMeasure;
	}

	// the take the track prefers: the take listened to on its track, none (null) on any other
	public TGTake preferred(TGTrack track) {
		return (track == this.track ? this.take : null);
	}

	// whether the output mix takes in the track, which it would as usual or not: the take's track always; alone, no other
	public boolean hears(TGTrack track, boolean usually) {
		return track == this.track || (!this.alone && usually);
	}

	// what the track sounds in each played measure, given what it would as usual: the take's track its takes; alone, every
	// other track nothing
	TGTrackSource[] sources(TGTrack track, TGTrackSource[] usually) {
		TGTrackSource[] sources = usually.clone();
		Arrays.fill(sources, (track == this.track ? TGTrackSource.TAKES : TGTrackSource.SILENCE));
		return (track == this.track || this.alone ? sources : usually);
	}
}
