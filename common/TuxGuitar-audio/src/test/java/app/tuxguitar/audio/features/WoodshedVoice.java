package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGTrack;

/**
 * Woodshed Guitar's dry voice (the README's "played by Woodshed Guitar's dry voice"): a tab track's notes rendered
 * offline through Woodshed Guitar with no profile, from one position to the stop, some notes at another fret for the
 * render only ("m1b2's note at fret 1, m2b3's at fret 5"), the tab left as written; and that render as the player plays
 * it, on the device's clock, its first sample where the first position sounds.
 */
final class WoodshedVoice {

	// what the player plays: "track 1 on Woodshed Guitar's dry voice"
	static final Pattern PLAYS = Pattern.compile("track (\\d+) on Woodshed Guitar's dry voice");
	private static final Pattern FRET = Pattern.compile("(m\\d+b[\\d.]+)'s(?: note)? at fret (\\d+)");

	private final float[] samples;

	private WoodshedVoice(float[] samples) {
		this.samples = samples;
	}

	// the track's notes rendered, the frets given changed for it
	static WoodshedVoice render(AudioWorld world, PluginSteps plugins, PlaySteps play, int track, SongPosition from, long stop, String frets) {
		plugins.haveChosenTheVst3Instrument("Woodshed Guitar", track);
		List<Runnable> restore = refret(world.track(track), frets);
		play.play(from, stop, 1);
		restore.forEach(Runnable::run);
		Heard heard = PlaySteps.heard(world);
		float[] tap = heard.tap(world.track(track), 0);
		return new WoodshedVoice(Arrays.copyOfRange(tap, heard.sampleAt(from, 0), tap.length));
	}

	// each note named set to its fret; what sets them back
	private static List<Runnable> refret(TGTrack track, String frets) {
		List<Runnable> restore = new ArrayList<Runnable>();
		Matcher fret = FRET.matcher(frets);
		while (fret.find()) {
			TGNote note = note(track, SongPosition.parse(fret.group(1)));
			int written = note.getValue();
			note.setValue(Integer.parseInt(fret.group(2)));
			restore.add(() -> note.setValue(written));
		}
		return restore;
	}

	// the first note of the beat that starts at the position
	private static TGNote note(TGTrack track, SongPosition position) {
		TGMeasure measure = track.getMeasure(position.measure() - 1);
		long tick = position.tick(track.getSong());
		TGBeat beat = measure.getBeats().stream().filter(each -> each.getStart() == tick).findFirst().orElseThrow(() -> new IllegalArgumentException("no beat at " + position));
		return beat.getVoice(0).getNote(0);
	}

	// the render on the device's clock, its first sample at the clock given (silence around it)
	LongToDoubleFunction at(long first) {
		return clock -> {
			long index = clock - first;
			return (Long.compareUnsigned(index, this.samples.length) < 0 ? this.samples[(int) index] : 0);
		};
	}
}
