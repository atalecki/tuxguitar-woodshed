package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * Which audio track Record arms when none is armed, on a song of a guitar track (track 1) and the audio tracks added.
 */
class TestRecordTrack {

	private final SongActionFixture fixture = new SongActionFixture();

	private TGTrack audioTrack(long... recordedAt) {
		TGTrack track = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(1));
		for (long at : recordedAt) {
			TGTake take = new TGTake(track.getNextTakeNumber(), new float[][] {{0f, 0f}}, 4, at);
			track.setNextTakeNumber(take.getNumber() + 1);
			track.getMeasure(0).addTakeClip(new TGTakeClip(take, 0, track.getMeasure(0).getLength(), 0, 120));
		}
		return track;
	}

	private int chosen() {
		return Optional.ofNullable(TGRecordTrack.of(this.fixture.song)).map(TGTrack::getNumber).orElse(0);
	}

	@Test
	void noneWithoutAnAudioTrack() {
		assertEquals(0, this.chosen());
	}

	@Test
	void theFirstAudioTrackWhenNoneWasRecordedTo() {
		this.audioTrack();
		this.audioTrack();
		assertEquals(2, this.chosen());
	}

	@Test
	void theAudioTrackRecordedToLast() {
		this.audioTrack(1000, 2000);
		this.audioTrack(1500, 3000);
		this.audioTrack(2500);
		assertEquals(3, this.chosen());
	}
}
