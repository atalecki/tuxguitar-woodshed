package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.action.TGStopListeningAction;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * Listening's life (README, Scoring: listening to a take, live): the audition held in the session only while the player
 * plays it, a second listen waiting for what plays to stop, Stop and the player's stop ending it, and ending it again
 * (or a stop told late) changing nothing. The player here only says what it was asked, and plays until it stops.
 *
 * Each case runs a script of what happens, joined by ", ", on a context of its own: "playing" (the player plays the
 * song), "start 1" (I listen to take 1, alone; "start 2": take 2 with the song), "stop" (I press Stop), "Stop" (the Stop
 * action), "stopped" (the player stops and says so), "told" (the player says it stopped while it plays). It reads what
 * the player was asked, then the take the session's audition holds ("-": none), then what watchers were told.
 */
public class TestTakeListening {

	/** A context of its own: a song with takes 1 and 2 on its audio track, listening, and a player that says what it was asked. */
	private static final class World implements TGTakeListening.Player {
		private final SongActionFixture fixture = new SongActionFixture();
		private final TGTakeListening listening = TGTakeListening.getInstance(fixture.context);
		private final List<String> asked = new ArrayList<String>();
		private final List<String> told = new ArrayList<String>();
		private final Map<String, TGAudition> auditions;
		private boolean playing;

		World() {
			TGSongManager songManager = new TGSongManager();
			TGSong song = songManager.newSong();
			TGTrack track = songManager.addAudioTrack(song, TGAudioInput.mono(1));
			track.getMeasure(0).addTakeClip(new TGTakeClip(new TGTake(1, new float[1], 44100), 0, 3840, 0, 120));
			track.getMeasure(0).addTakeClip(new TGTakeClip(new TGTake(2, new float[1], 44100), 0, 3840, 0, 120));
			auditions = Map.of("1", TGAudition.of(track, TGTakes.span(track, 1), true), "2", TGAudition.of(track, TGTakes.span(track, 2), false));
			listening.addWatcher(() -> told.add(listening.isListening() ? "listening" : "ended"));
		}

		public boolean isPlaying() {
			return this.playing;
		}

		public void play(TGAudition audition) {
			asked.add("play " + audition.getTake().getNumber());
			this.playing = true;
		}

		public void stop() {
			asked.add("stop");
		}

		public void restore() {
			asked.add("restore");
		}

		String run(String script) {
			for (String step : script.split(", ")) {
				this.steps().get(step).run();
			}
			TGAudition audition = TGAudioSession.getInstance(fixture.context).getAudition();
			return String.join(", ", asked) + " | " + (audition == TGAudition.NONE ? "-" : String.valueOf(audition.getTake().getNumber())) + " | " + String.join(", ", told);
		}

		private Map<String, Runnable> steps() {
			return Map.of("playing", () -> this.playing = true, "start 1", () -> listening.start(auditions.get("1"), this), "start 2", () -> listening.start(auditions.get("2"), this),
				"stop", listening::stop, "Stop", () -> fixture.execute(new TGStopListeningAction(fixture.context)), "told", listening::stopped, "stopped", () -> {
					this.playing = false;
					listening.stopped();
				});
		}
	}

	// script, then what it reads
	@Test
	public void listeningsLife() {
		Map<String, String> cases = new LinkedHashMap<String, String>();
		// with nothing playing it starts at once; the take's end ends it
		cases.put("start 1", "play 1 | 1 | listening");
		cases.put("start 1, stopped", "play 1, restore | - | listening, ended");
		// while the song plays, that is stopped first, and listening starts once it has
		cases.put("playing, start 1", "stop | - | ");
		cases.put("playing, start 1, stopped", "stop, play 1 | 1 | listening");
		// a second listen ends the first, then plays; one asked while another waits replaces it
		cases.put("start 1, start 2, stopped", "play 1, stop, restore, play 2 | 2 | listening, ended, listening");
		cases.put("playing, start 1, start 2, stopped", "stop, stop, play 2 | 2 | listening");
		// Stop ends it at once; again, or the player's stop after it, changes nothing
		cases.put("start 1, stop", "play 1, stop, restore | - | listening, ended");
		cases.put("start 1, stop, stop, stopped", "play 1, stop, restore | - | listening, ended");
		cases.put("start 1, Stop, Stop", "play 1, stop, restore | - | listening, ended");
		// Stop while a listen waits keeps it from starting; with nothing listened to, nothing
		cases.put("playing, start 1, stop, stopped", "stop | - | ");
		cases.put("stop, stopped", " | - | ");
		// a stop told while the player plays again is passed over
		cases.put("start 1, told", "play 1 | 1 | listening");
		assertAll(cases.entrySet().stream().map(entry -> () -> assertEquals(entry.getValue(), new World().run(entry.getKey()), entry.getKey())));
	}

	@Test
	public void theStopActionSucceedsAndAWatcherRemovedIsToldNothing() {
		World world = new World();
		Runnable watcher = () -> world.told.add("removed one");
		world.listening.addWatcher(watcher);
		world.listening.removeWatcher(watcher);

		assertEquals("play 1, stop, restore | - | listening, ended / true", world.run("start 1, Stop") + " / " + world.fixture.actionContext.getAttribute(TGActionBase.ATTRIBUTE_SUCCESS));
	}

	@Test
	public void oneListeningPerContext() {
		World world = new World();

		assertSame(world.listening, TGTakeListening.getInstance(world.fixture.context));
	}
}
