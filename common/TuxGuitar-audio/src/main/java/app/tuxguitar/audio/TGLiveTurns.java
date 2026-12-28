package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.player.base.MidiPracticeTurn;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGSong;

/**
 * An interleaved practice session as it plays live: the passes its sequence holds so far (MidiPracticeTurn: one after the
 * other in the sequence's ticks, from its first), played as offline (TGTurn.unit: each its Count In, then what its
 * span plays; a turn's first pass after the break before it, the others continuing it), on one timeline from the
 * session's first turn. A turn laid after the gap the player held while its course waited for scores (adapting to them:
 * it starts after the pass before ends) has that gap before its break, as long as its ticks last at the tempo the pass
 * before ended at. The transport tells where the sequence plays, in its
 * quarter notes; a turn moves its measures there from where the song has them, so in its Count In the song's quarter
 * note runs back from its first measure, as the timeline tells it.
 */
public final class TGLiveTurns {

	private TGLiveTurns() {
	}

	// the passes played, each at its tempo scale, from the timeline's sample 0
	public static TGTimeline timeline(TGSong song, List<MidiPracticeTurn> laid, int sampleRate) {
		List<TGTurn> turns = new ArrayList<TGTurn>();
		for (int index = 0; index < laid.size(); index++) {
			turns.add(pass(song, laid, index, sampleRate));
		}
		return TGTimeline.of(song, turns, sampleRate);
	}

	// the pass (by index) as a turn of the timeline (of its turn's plan, when a session laid it): one that continues the
	// turn of the pass before it, or one that opens a turn after the gap and its break, as long as the sequence's ticks
	// of its break last at its first measure's tempo
	private static TGTurn pass(TGSong song, List<MidiPracticeTurn> laid, int index, int sampleRate) {
		MidiPracticeTurn played = laid.get(index);
		TGTurn alone = TGTurn.unit(song, played.getSpan(), index, played.getScale(), header -> played.getClicks(), sampleRate);
		TGTurn unit = played.getPlan().map(alone::of).orElse(alone);
		if (index > 0 && laid.get(index - 1).getTurn() == played.getTurn()) {
			return unit.continuing(unit.getCountIn());
		}
		return unit.afterBreak(gap(laid, index, sampleRate) + TGSampleTime.samples(played.getRest(), TGSampleTime.tempo(played.getFirst(), played.getScale()), sampleRate));
	}

	// the samples of the gap before the pass (by index): the sequence's ticks from where the pass before ends to where it
	// starts, at the tempo that one ended at (none before the first, nor after a pass it follows at once)
	private static long gap(List<MidiPracticeTurn> laid, int index, int sampleRate) {
		if (index == 0) {
			return 0;
		}
		MidiPracticeTurn before = laid.get(index - 1);
		return TGSampleTime.samples(laid.get(index).getStart() - before.getEnd(), TGSampleTime.tempo(before.getLast(), before.getScale()), sampleRate);
	}

	// the song's quarter note the sequence's plays (without turns, the song plays: the same one)
	static double songQuarters(List<MidiPracticeTurn> laid, double quarters) {
		return quarters - (laid.isEmpty() ? 0 : laid.get(turnAt(laid, quarters)).getMove() / (double) TGDuration.QUARTER_TIME);
	}

	// the timeline's sample (see timeline) the sequence's quarter note plays on: from where its turn's first measure
	// starts playing, back by the song's ticks before that (its Count In), on by those of each of the turn's measures it
	// has reached (in score order, what its span plays of each, from one tick of it to another), each at its tempo
	static long sampleAt(TGTimeline timeline, List<MidiPracticeTurn> laid, double quarters) {
		int turn = turnAt(laid, quarters);
		double tick = (songQuarters(laid, quarters) + 1) * TGDuration.QUARTER_TIME;
		int first = timeline.firstOf(turn);
		long sample = timeline.start(first) + samples(timeline, first, Math.min(0, ticksInto(timeline.get(first), tick) - timeline.get(first).getFrom()));
		for (int index = first; index < timeline.firstOf(turn + 1); index++) {
			TGPlayedMeasure measure = timeline.get(index);
			sample += samples(timeline, index, Math.max(measure.getFrom(), Math.min(measure.getTo(), ticksInto(measure, tick))) - measure.getFrom());
		}
		return sample;
	}

	// how far into the played measure's own ticks the song's tick is (before it: less than 0)
	private static double ticksInto(TGPlayedMeasure measure, double tick) {
		return tick - measure.getHeader().getStart();
	}

	// the samples the ticks last at the played measure's tempo
	private static long samples(TGTimeline timeline, int index, double ticks) {
		return Math.round(ticks * 60.0 * timeline.getSampleRate() / (TGDuration.QUARTER_TIME * timeline.get(index).getTempo()));
	}

	// the turn the sequence's quarter note is in: the last one that starts there or before (the first, before them all)
	private static int turnAt(List<MidiPracticeTurn> laid, double quarters) {
		double tick = (quarters + 1) * TGDuration.QUARTER_TIME;
		int turn = 0;
		while (turn + 1 < laid.size() && laid.get(turn + 1).getStart() <= tick) {
			turn++;
		}
		return turn;
	}
}
