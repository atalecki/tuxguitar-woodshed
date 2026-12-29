package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiSequencerEmpty;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTrack;

/**
 * What the main window shows while it records: a light, how long the song has played, the armed tracks, and a warning
 * once an input has delivered no sound for 3 seconds of a song whose tab has had a note to play. The song has 4 measures
 * of 4/4: a guitar whose first note is on measure 2, and an audio track "Voice", armed, on input 2. The test moves the
 * clock and where the song plays.
 */
class TestRecordingLight {

	private static final String SILENT = "No sound from input 2: check the cable, the volume and the input's gain. Still recording.";

	private final SongActionFixture fixture = new SongActionFixture();
	private final TGAudioSession session = TGAudioSession.getInstance(this.fixture.context);
	private final TGTrack guitar = this.fixture.song.getTrack(0);
	private final TGTrack voice = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(2));
	private long now = 50000;
	private long playhead = TGRecordingLight.NOWHERE;
	private final TGRecordingLight light = new TGRecordingLight(this.fixture.context, () -> this.playhead, () -> this.now);

	TestRecordingLight() {
		TGDocumentManager.getInstance(this.fixture.context).setSong(this.fixture.song);
		this.fixture.measureCount(4);
		this.noteOn(this.guitar, 2);
		this.voice.setName("Voice");
		this.session.arm(this.voice);
	}

	private void noteOn(TGTrack track, int measure) {
		this.fixture.note(this.fixture.beat(track.getMeasure(measure - 1), 0), 1, 5);
	}

	// "<time> <tracks> <warning>", or "off"
	private String read() {
		return TuxGuitarMessages.english(() -> this.light.read()
			.map(shown -> (shown.getTime() + " " + shown.getTracks().stream().map(TGTrack::getName).collect(Collectors.joining("+")) + " " + shown.getWarning()).trim()).orElse("off"));
	}

	private void hears(TGTrack track, float amplitude) {
		this.session.getInputLevel(track).deliver(new float[][] {{amplitude}});
	}

	// the song plays the start of the measure (from 1), a tick on from it so that it moves
	private String playing(int measure) {
		this.playhead = this.guitar.getMeasure(measure - 1).getStart() + 1;
		return this.read();
	}

	private String after(long millis) {
		this.now += millis;
		return this.read();
	}

	// recording, the song about to play from measure 1
	private void record() {
		this.session.setRecording(true);
		this.playhead = this.guitar.getMeasure(0).getStart();
		this.read();
	}

	@Test
	void itIsLitWhileARecordingOrAPracticeSessionRecords() {
		String before = this.read();
		this.session.setRecording(true);
		String recording = this.read();
		this.session.setRecording(false);
		String between = this.read();
		this.session.setPracticeRecording(true);
		assertEquals("off | 0:00 Voice | off | 0:00 Voice", String.join(" | ", before, recording, between, this.read()));
	}

	// a Count In plays before the song does: the time runs from where the song starts, and again from 0:00 next time
	@Test
	void theTimeRunsFromWhereTheSongStartsPlaying() {
		this.record();
		String countIn = this.after(4000);
		this.playing(1);
		String played = this.after(65900);
		this.session.setRecording(false);
		this.read();
		this.record();
		assertEquals("0:00 Voice | 1:05 Voice | 0:00 Voice", String.join(" | ", countIn, played, this.after(1000)));
	}

	@Test
	void anInputSilentThreeSecondsAfterTheFirstNoteWasDueIsWarnedOf() {
		this.record();
		this.playing(1);
		String rests = this.after(20000);
		this.playing(2);
		assertEquals("0:20 Voice | 0:22 Voice | 0:23 Voice " + SILENT, String.join(" | ", rests, this.after(2999), this.after(1)));
	}

	// where the song waits for its first note (a Count In, a practice session's break) nothing is due yet
	@Test
	void aNoteTheSongWaitsOnIsNotDue() {
		this.session.setRecording(true);
		this.playhead = this.guitar.getMeasure(1).getStart();
		this.read();
		assertEquals("0:00 Voice", this.after(10000));
	}

	// the player moved to where playing starts: it does not play from there yet
	@Test
	void theSongIsNotPlayingUntilItMovesOnFromWhereItStarts() {
		this.session.setRecording(true);
		this.read();
		this.playing(2);
		assertEquals("0:00 Voice", this.after(10000));
	}

	// hum is no sound, a note is; once heard, a rest is not warned of
	@Test
	void theWarningGoesOnceTheInputIsHeardAndDoesNotComeBack() {
		this.record();
		this.playing(2);
		this.hears(this.voice, 1 / 256f);
		String hum = this.after(3000);
		this.hears(this.voice, 0.004f);
		String heard = this.after(0);
		for (int block = 0; block < 200; block++) {
			this.hears(this.voice, 0f);
		}
		assertEquals("0:03 Voice " + SILENT + " | 0:03 Voice | 0:13 Voice", String.join(" | ", hum, heard, this.after(10000)));
	}

	// what was heard in one recording does not count in the next
	@Test
	void theNextRecordingListensAnew() {
		this.hears(this.voice, 0.5f);
		this.record();
		this.session.setRecording(false);
		this.read();
		for (int block = 0; block < 200; block++) {
			this.hears(this.voice, 0f);
		}
		this.record();
		this.playing(2);
		assertEquals("0:03 Voice " + SILENT, this.after(3000));
	}

	@Test
	void onlyTheInputsThatAreSilentAreNamed() {
		TGTrack pair = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.stereo(3, 4));
		pair.setName("Pair");
		this.session.arm(pair);
		this.record();
		this.playing(2);
		String both = this.after(3000);
		this.hears(this.voice, 0.5f);
		assertEquals("0:03 Voice+Pair " + SILENT.replace("2", "2, 3, 4") + " | 0:03 Voice+Pair " + SILENT.replace("2", "3, 4"), both + " | " + this.after(0));
	}

	// with several tabs, the one I follow says when I am to play; following none of them, any tab's note does
	@Test
	void theTabFollowedSaysWhenTheFirstNoteIsDue() {
		TGTrack bass = this.fixture.songManager.addTrack(this.fixture.song);
		this.noteOn(bass, 1);
		this.light.setFollowed(() -> this.guitar);
		this.record();
		this.playing(1);
		String followed = this.after(3000);
		this.session.setRecording(false);
		this.read();
		this.light.setFollowed(() -> this.voice);
		this.record();
		this.playing(1);
		assertEquals("0:03 Voice | 0:03 Voice " + SILENT, followed + " | " + this.after(3000));
	}

	// the player's tick runs on through a repeat: measure 1 played again is measure 1, whose rest makes nothing due, then
	// measure 2. While the player counts in, its sequencer does not run
	@Test
	void itFollowsThePlayerThroughARepeat() {
		boolean[] sequencing = {false};
		MidiPlayer player = MidiPlayer.getInstance(this.fixture.context);
		player.loadSequencer(new MidiSequencerEmpty() {
			public boolean isRunning() {
				return sequencing[0];
			}
		});
		this.fixture.song.getMeasureHeader(0).setRepeatClose(1);
		// as the player does when it starts to play
		player.updateLoop(true);
		TGRecordingLight following = new TGRecordingLight(this.fixture.context, () -> TGRecordingLight.playhead(this.fixture.context), () -> this.now);
		this.session.setRecording(true);
		long length = this.guitar.getMeasure(0).getLength();
		List<String> read = new ArrayList<String>();
		for (long tick : new long[] {1, 2, length + 1, 2 * length + 1, 2 * length + 2}) {
			player.setTickPosition(this.guitar.getMeasure(0).getStart() + tick);
			this.now += 3000;
			read.add(TuxGuitarMessages.english(() -> following.read().map(shown -> shown.getTime() + shown.getWarning()).get()));
			sequencing[0] = true;
		}
		assertEquals("0:00 | 0:00 | 0:00 | 0:03 | 0:06" + SILENT, String.join(" | ", read));
	}

	// a tab without a note says nothing: I may play from where the song does
	@Test
	void withoutANoteInTheTabSoundIsDueFromTheStart() {
		this.guitar.getMeasure(1).getBeat(0).getVoice(0).clearNotes();
		this.record();
		this.playing(1);
		assertEquals("0:03 Voice " + SILENT, this.after(3000));
	}
}
