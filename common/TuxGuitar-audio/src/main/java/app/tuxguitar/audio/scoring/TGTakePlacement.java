package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntFunction;

import app.tuxguitar.audio.TGPlayedMeasure;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.player.base.MidiNoteSound;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * Where the measures of the song sit in a take, in the order the take holds them: each measure's header and the clip of
 * the take it holds (from which tick to which, where a tick sits in the take's samples, at the tempo it was recorded
 * at). A take holds one stretch of song time without a jump, so its measures follow each other in the song. Immutable.
 */
public final class TGTakePlacement implements MidiNoteSound.PlayedMeasures {

	private final List<TGMeasureHeader> headers;
	private final List<TGTakeClip> clips;

	// the measures and their clips, in the order the take holds them
	public TGTakePlacement(List<TGMeasureHeader> headers, List<TGTakeClip> clips) {
		this.headers = Collections.unmodifiableList(new ArrayList<TGMeasureHeader>(headers));
		this.clips = Collections.unmodifiableList(new ArrayList<TGTakeClip>(clips));
	}

	// where the take sits on its track: the measures holding a clip of it, by where their audio starts in it
	public static TGTakePlacement of(TGTrack track, TGTake take) {
		List<TGMeasure> measures = new ArrayList<TGMeasure>();
		List<TGTakeClip> clips = new ArrayList<TGTakeClip>();
		Iterator<TGMeasure> all = track.getMeasures();
		while (all.hasNext()) {
			TGMeasure measure = all.next();
			measure.getTakeClips().stream().filter(clip -> clip.getTake() == take).forEach(clip -> {
				measures.add(measure);
				clips.add(clip);
			});
		}
		List<Integer> order = new ArrayList<Integer>();
		for (int i = 0; i < clips.size(); i++) {
			order.add(i);
		}
		order.sort(Comparator.comparingInt(i -> clips.get(i).getFirstSample()));
		return new TGTakePlacement(map(order, i -> measures.get(i).getHeader()), map(order, clips::get));
	}

	// where a take of the played measures from first to last of the timeline (a stretch without a jump) holds them: each
	// measure's clip from its first tick played to its last, its audio from the sample of the take where the measure
	// started playing, at the tempo it played at
	public static TGTakePlacement of(TGTake take, TGTimeline timeline, int first, int last) {
		List<TGMeasureHeader> headers = new ArrayList<TGMeasureHeader>();
		List<TGTakeClip> clips = new ArrayList<TGTakeClip>();
		for (int index = first; index <= last; index++) {
			TGPlayedMeasure measure = timeline.get(index);
			headers.add(measure.getHeader());
			clips.add(new TGTakeClip(take, measure.getFrom(), measure.getTo(), (int) (timeline.start(index) - timeline.start(first)), measure.getTempo()));
		}
		return new TGTakePlacement(headers, clips);
	}

	// the same placement on copies of its measures' headers, apart from the song's, which may change meanwhile
	public TGTakePlacement copy() {
		TGFactory factory = new TGFactory();
		List<TGMeasureHeader> copies = new ArrayList<TGMeasureHeader>();
		this.headers.forEach(header -> copies.add(header.clone(factory)));
		return new TGTakePlacement(copies, this.clips);
	}

	private static <T> List<T> map(List<Integer> order, IntFunction<T> value) {
		List<T> mapped = new ArrayList<T>();
		order.forEach(i -> mapped.add(value.apply(i)));
		return mapped;
	}

	public int count() {
		return this.clips.size();
	}

	// the index of the placed measure in the song (and in each track)
	public int indexOf(int placed) {
		return this.headers.get(placed).getNumber() - 1;
	}

	// the measures follow each other in the song: none is moved
	public long moveOf(int placed) {
		return 0;
	}

	public TGMeasureHeader getHeader(int placed) {
		return this.headers.get(placed);
	}

	public TGTakeClip getClip(int placed) {
		return this.clips.get(placed);
	}

	// where the tick of the placed measure (from the measure's start) sits in the take, in seconds
	public double seconds(int placed, long tick) {
		TGTakeClip clip = this.clips.get(placed);
		return clip.sampleAt(tick) / (double) clip.getSource().getSampleRate();
	}

	// how long the ticks last in the placed measure as heard, in seconds
	public double duration(int placed, long ticks) {
		return ticks * 60.0 / (TGDuration.QUARTER_TIME * this.clips.get(placed).getTempo());
	}

	// the placed measure the moment is in (the first's, before it; the last's, after it)
	public int placedAt(double seconds) {
		int placed = 0;
		while (placed + 1 < this.count() && this.seconds(placed + 1, this.clips.get(placed + 1).getStart()) <= seconds) {
			placed++;
		}
		return placed;
	}

	// where the take's measures start and end, in seconds
	public double start() {
		return this.seconds(0, this.clips.get(0).getStart());
	}

	public double end() {
		int last = this.count() - 1;
		return this.seconds(last, this.clips.get(last).getEnd());
	}

	// the start of the beat of the placed measure nearest before the moment, in ticks from the measure's start
	public long beatBefore(int placed, double seconds) {
		long beat = this.headers.get(placed).getTimeSignature().getDenominator().getTime();
		long tick = this.clips.get(placed).getStart() / beat * beat;
		while (tick + beat < this.clips.get(placed).getEnd() && this.seconds(placed, tick + beat) <= seconds) {
			tick += beat;
		}
		return tick;
	}
}
