package app.tuxguitar.editor.action.transport;

import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * How many of a song's tracks are armed to record from, for those that cannot ask the audio feature (the Click-Up
 * panel offers "Adapt to my scores" only with one: TGClickUpLadder.canAdapt). The audio feature gives its count when it
 * installs (its session start); without it, none. One per context.
 */
public final class TGArmedTracks {

	// set once the audio feature installs, read by the UI
	private volatile ToIntFunction<TGSong> counter = song -> 0;

	private TGArmedTracks() {
	}

	public static TGArmedTracks getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGArmedTracks.class.getName(), unused -> new TGArmedTracks());
	}

	// what counts the armed tracks of a song from now on
	public void setCounter(ToIntFunction<TGSong> counter) {
		this.counter = counter;
	}

	public int count(TGSong song) {
		return this.counter.applyAsInt(song);
	}
}
