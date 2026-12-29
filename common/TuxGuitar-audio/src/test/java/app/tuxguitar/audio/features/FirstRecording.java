package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGRecordStart;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGScoreRecordingAction;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.models.TGTrack;

/**
 * Record pressed for the first time on an audio device, up to the recording: it asks which input to record from, and
 * the recording notes the input channels it would record.
 */
final class FirstRecording {

	private final AudioWorld world;
	private final List<Integer> recorded = new ArrayList<Integer>();
	private IntConsumer asked;

	FirstRecording(AudioWorld world) {
		this.world = world;
		world.fixture().map(new Recording(), new Scoring());
		TGRecordStart.getInstance(world.fixture().context).setQuestion((device, channels, chosen) -> this.asked = chosen);
	}

	void press() {
		TGRecordStart.getInstance(this.world.fixture().context).press(0);
	}

	boolean isAsked() {
		return this.asked != null;
	}

	void choose(int channel) throws InterruptedException {
		this.asked.accept(channel);
		for (Thread thread : this.world.threads().run()) {
			thread.join();
		}
	}

	// the input channels of the tracks recorded
	List<Integer> getRecorded() {
		return this.recorded;
	}

	private int input(TGTrack track) {
		return this.world.channel(track).getAudioInput().getChannel(0);
	}

	private final class Recording extends TGActionBase {
		Recording() {
			super(FirstRecording.this.world.fixture().context, TGRecordAction.NAME);
		}

		protected void processAction(TGActionContext context) {
			FirstRecording first = FirstRecording.this;
			first.world.session().getArmedTracks(first.world.song()).forEach(track -> first.recorded.add(first.input(track)));
			context.setAttribute(TGRecordAction.ATTRIBUTE_TAKES, 1);
			context.setAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES, Collections.emptyMap());
		}
	}

	private final class Scoring extends TGActionBase {
		Scoring() {
			super(FirstRecording.this.world.fixture().context, TGScoreRecordingAction.NAME);
		}

		protected void processAction(TGActionContext context) {
		}
	}
}
