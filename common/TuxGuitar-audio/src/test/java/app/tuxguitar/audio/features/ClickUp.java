package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;

import app.tuxguitar.audio.TGSessionRecording;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.action.TGPractiseAction;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeUnderWay;

/**
 * Interleaved click-up in a scenario: the settings as the steps set them, and the click-up started last, its steps
 * worked out and its course, recording the tracks armed (or why starting was refused); practising it plays it offline,
 * or live as the app starts it (the course the player plays is kept). Adapting to my scores offline, the action works
 * its course out (refused with no track armed) and tells the player playing along what plays as each try joins it.
 * Cucumber makes one per scenario and gives it to every step class that takes it.
 */
public class ClickUp {

	private final AudioWorld world;
	private final TGClickUpSettings settings = new TGClickUpSettings();
	private TGClickUpLadder ladder;
	// the course of the click-up started last, as its play would record the tracks armed
	private TGPracticeCourse course;
	// the course the player plays live (null: none started live)
	private TGPracticeCourse playing;

	public ClickUp(AudioWorld world) {
		this.world = world;
	}

	TGClickUpSettings settings() {
		return this.settings;
	}

	// starting interleaved click-up as set: its steps and its course, or the reason it is refused, as the world's refusal
	// (no playback)
	void start() {
		this.ladder = this.world.start(() -> this.withCourse(TGClickUpLadder.of(this.settings, this.world.song())));
	}

	// the ladder, once its course recording the tracks a session records is made (adapting, refused with none)
	private TGClickUpLadder withCourse(TGClickUpLadder ladder) throws TGPracticeRefusal {
		int recorded = TGSessionRecording.tracks(this.world.fixture().context, this.world.song()).size();
		this.course = ladder.course(MidiPlayer.getInstance(this.world.fixture().context).getCountDown()::clicks, recorded);
		return ladder;
	}

	// the course of the click-up started last, which must have been accepted
	TGPracticeCourse course() {
		this.world.accepted(this.ladder, "interleaved click-up");
		return this.course;
	}

	// whether starting was accepted
	boolean isStarted() {
		return this.ladder != null;
	}

	// the click-up started last, which must have been accepted
	TGClickUpLadder ladder() {
		return this.world.accepted(this.ladder, "interleaved click-up");
	}

	// starts it as set, then practises it offline (TGPractiseAction) to its end
	void practise() {
		this.practise(planned -> {
		}, this.world::execute);
		assertTrue(this.world.succeeded());
	}

	// as practise, the player playing along what it is about to play (along), the action run as run does (it may be
	// refused: the world's attempt); adapting, along is told what plays each time a try joins it
	void practise(Consumer<TGTimeline> along, Consumer<TGActionBase> run) {
		if (this.settings.isAdapting()) {
			this.ladder = this.world.start(() -> TGClickUpLadder.of(this.settings, this.world.song()));
			this.world.fixture().actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_ALONG, along);
		} else {
			along.accept(this.planned());
		}
		this.world.fixture().actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_CLICK_UP, this.ladder());
		run.accept(new TGPractiseAction(this.world.fixture().context));
	}

	// starts it as set: what it plays, offline
	TGTimeline planned() {
		this.start();
		return TGPractiseAction.timeline(this.world.fixture().context, this.world.song(), this.ladder());
	}

	// starts it live as the app does (TGTransportClickUpAction), keeping the course the player plays
	void startLive() {
		this.tryLive();
		assertTrue(this.world.succeeded(), "interleaved click-up live was refused: " + this.world.refusal());
	}

	// as startLive, the start may be refused (the world's attempt)
	void tryLive() {
		this.world.fixture().actionContext.setAttribute(TGTransportClickUpAction.ATTRIBUTE_SETTINGS, this.settings);
		this.world.attempt(new TGTransportClickUpAction(this.world.fixture().context));
		this.playing = TGPracticeUnderWay.getInstance(this.world.fixture().context).getCourse();
	}

	// the course the player played live, which must have started
	TGPracticeCourse playing() {
		return this.world.accepted(this.playing, "interleaved click-up live");
	}
}
