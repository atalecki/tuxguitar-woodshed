package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import app.tuxguitar.audio.LivePlay;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGListenToTakeAction;
import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.util.TGSynchronizer;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps that listen to a take live, as the app does: TGListenToTakeAction on the live audio device, so the app's player
 * plays the take's measures (TGLiveListening) on the TuxGuitar Synthesizer's sample clock through the live device
 * (LivePlay), until it stops by itself at the end of the take's last measure. Track 1 sounds MIDI note BASE plus the
 * measure's number on every beat (as in LivePractisingSteps), heard the chain delay later.
 */
public class LiveListeningSteps {

	private static final int BASE = 35;
	// the most blocks listening plays on for: more than a take of a few measures lasts
	private static final int MOST = 2000;
	// clear of a beat's edges when reading its note
	private static final int EDGE = 2048;
	private static final int BEATS = 4;
	// a note's tone sounds above SOUNDS; none above -60 dBFS is silent
	private static final double SOUNDS = 0.01;
	private static final double SILENT = 0.001;
	// a note a semitone away from one that sounds is read at about a tenth of its level: well under QUIET of it
	private static final double QUIET = 0.25;

	private final AudioWorld world;
	private final LivePractisingSteps live;

	public LiveListeningSteps(AudioWorld world, LivePractisingSteps live) {
		this.world = world;
		this.live = live;
	}

	// as the Takes window asks, the live device the session's: listening starts, the player's start runs here, then the
	// device plays a block and the play loop takes a turn until the player stops; what the player handed to the UI thread
	// (its stop, told to listening) runs then, and the synthesizer's channels close
	@When("^I listen live to take (\\d+) of track (\\d+) (alone|with the song)$")
	public void listenLive(int take, int number, String how) throws TGAudioDeviceException, MidiPlayerException {
		List<Runnable> later = new ArrayList<Runnable>();
		TGSynchronizer.getInstance(world.fixture().context).setController(later::add);
		MidiPlayer player = live.player();
		player.loadSequencer(new MidiSequencerImpl(world.fixture().context));
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, world.track(number));
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, take);
		world.fixture().actionContext.setAttribute(TGListenToTakeAction.ATTRIBUTE_ALONE, how.equals("alone"));
		world.setLive(LivePlay.run(world.fixture().context, world.synthesizer(), world.backend(), () -> {
			world.execute(new TGListenToTakeAction(world.fixture().context));
			world.threads().runStartHere();
		}, block -> player.runPlayLoopProcess() && block < MOST));
		later.forEach(Runnable::run);
		player.stop();
		player.closeChannels();
	}

	// each beat of the first measure (from Play, as heard) sounds the first measure's note and not the next one's, then
	// each beat of the measure after it the next measure's note and not the first one's
	@Then("live, track 1 sounds measure {int}'s note on every beat from Play, then measure {int}'s")
	public void soundsTheMeasures(int first, int next) {
		IntStream.range(0, BEATS).forEach(beat -> assertBeat(beat, BASE + first, BASE + next));
		IntStream.range(BEATS, 2 * BEATS).forEach(beat -> assertBeat(beat, BASE + next, BASE + first));
	}

	// the beat (from 0, from Play as heard) sounds the note, and the other one is not played: read at most a little at
	// its pitch, a semitone away (QUIET of the note's level)
	private void assertBeat(int beat, int note, int other) {
		long from = world.chainDelay() + beat * LivePractisingSteps.beat() + EDGE;
		long to = from + LivePractisingSteps.beat() - 2 * EDGE;
		double sounds = live.levelOf(note, from, to);
		double others = live.levelOf(other, from, to);
		assertTrue(sounds > SOUNDS && others < QUIET * sounds,"beat " + (beat + 1) + " from Play: note " + note + " at " + sounds + ", note " + other + " at " + others);
	}

	// none of the song's measures' notes, over all the output
	@Then("live, track 1 is not heard")
	public void notHeard() {
		int length = world.live()[0].length;
		IntStream.rangeClosed(1, world.song().countMeasureHeaders()).forEach(measure -> {
			double level = live.levelOf(BASE + measure, 0, length);
			assertTrue(level < SILENT, "measure " + measure + "'s note at " + level + " over " + length + " samples");
		});
	}
}
