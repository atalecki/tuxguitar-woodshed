package app.tuxguitar.audio.action;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.TGTurn;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.song.models.TGSong;

/**
 * An adapting click-up's tries played offline so far (TGPractiseAction), one after the other, each its course's next
 * turn as its schedule plans it, up to the stop sample: the next one plays while the course has one decided, fewer
 * than MOST have played, and the stop sample is not reached. What plays is told the one playing along each time a try
 * joins it.
 */
final class TGPractisedTries {

	// the most tries an adapting click-up plays offline
	static final int MOST = 50;

	private final TGSong song;
	private final int sampleRate;
	private final long stop;
	private final Consumer<TGTimeline> along;
	private final List<TGTurn> turns = new ArrayList<TGTurn>();
	private TGTimeline played;

	TGPractisedTries(TGSong song, int sampleRate, long stop, Consumer<TGTimeline> along) {
		this.song = song;
		this.sampleRate = sampleRate;
		this.stop = stop;
		this.along = along;
		this.played = TGTimeline.of(song, this.turns, sampleRate);
	}

	// whether the next try plays
	boolean goOn(TGPracticeAdapting adapting) {
		return this.turns.size() < MOST && adapting.isDecided() && !adapting.isClimbed() && this.played.length() < this.stop;
	}

	// the next try added (along told): where its measures start among those played
	int add(TGPracticeCourse course) {
		int from = this.played.count();
		this.turns.addAll(TGTurn.planned(this.song, course.next(), this.turns.size(), 0, course::clicks, this.sampleRate));
		this.played = TGTimeline.of(this.song, this.turns, this.sampleRate);
		this.along.accept(this.played);
		return from;
	}

	TGTimeline played() {
		return this.played;
	}

	// what played before the stop sample
	TGTimeline heard() {
		return this.played.until(this.stop);
	}
}
