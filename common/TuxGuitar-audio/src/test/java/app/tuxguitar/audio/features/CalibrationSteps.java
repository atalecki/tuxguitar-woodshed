package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntConsumer;

import app.tuxguitar.audio.Cable;
import app.tuxguitar.audio.CalibrationRig;
import app.tuxguitar.audio.Meters;
import app.tuxguitar.audio.Strummer;
import app.tuxguitar.audio.TGAudioStatus;
import app.tuxguitar.audio.TGCalibration;
import app.tuxguitar.audio.TGCalibrationFinding;
import app.tuxguitar.audio.TGCalibrationRefusal;
import app.tuxguitar.audio.TGCalibrationWay;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.audio.action.TGPlayAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnderWay;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps on calibrating the recording offset: on the app's live audio, its device the Test Interface with a cable from
 * its output to its input (CalibrationRig, Cable). The other steps' device, the Test Interface offline, is the
 * session's again once a calibration has ended.
 */
public class CalibrationSteps {

	private static final int INPUT_CHANNELS = 2;

	private final AudioWorld world;
	private final Strummer strummer;
	private final Cable cable;
	private TGCalibrationWay way = TGCalibrationWay.ECHO;
	private CalibrationRig rig;
	private int inputChannels = INPUT_CHANNELS;
	private int longer;
	private int openings;
	private TGCalibrationFinding finding;
	private Optional<TGCalibrationRefusal> refusal;
	private FirstRecording firstRecording;

	public CalibrationSteps(AudioWorld world) {
		this.world = world;
		this.strummer = new Strummer(world.device(), () -> world.device().getRealRoundTrip());
		this.cable = new Cable(strummer, () -> world.device().getRealRoundTrip() + (rig.getBackend().countOpenings() > openings ? longer : 0));
	}

	@Given("a cable carries the output to input channel {int}")
	public void carry(int channel) {
		cable.carry(channel);
	}

	private static double gain(double quieter) {
		return Math.pow(10, -quieter / 20);
	}

	@Given("a cable carries the output to input channel {int}, {int} dB quieter")
	public void carryQuieter(int channel, int quieter) {
		cable.carry(channel);
		cable.setGain(gain(quieter));
	}

	@Given("a cable carries the output to input channel {int}, upside down")
	public void carryUpsideDown(int channel) {
		cable.carry(channel);
		cable.setGain(-1);
	}

	@Given("a cable carries the output to input channel {int}, with noise at {int} dBFS")
	public void carryNoisily(int channel, int noise) {
		cable.carry(channel);
		cable.setNoise(gain(-noise));
	}

	@Given("a cable carries the output to input channel {int}, {int} dB quieter, with noise at {int} dBFS")
	public void carryQuieterAndNoisily(int channel, int quieter, int noise) {
		carryQuieter(channel, quieter);
		cable.setNoise(gain(-noise));
	}

	@Given("a cable carries the output to input channel {int}, its echo {int} dB quieter {int} ms later")
	public void carryWithAnEcho(int channel, int quieter, int milliseconds) {
		cable.carry(channel);
		cable.setEcho(gain(quieter), milliseconds * TestInterface.SAMPLE_RATE / 1000);
	}

	@Given("a cable carries the output to input channel {int}, {int} of each 8 clicks arriving {int} ms late")
	public void carrySpoilt(int channel, int spoilt, int milliseconds) {
		cable.carry(channel);
		cable.spoil(spoilt, milliseconds * TestInterface.SAMPLE_RATE / 1000);
	}

	@Given("nothing carries the output to an input")
	public void carryNothing() {
		cable.carry(0);
	}

	@Given("the cable now carries the output to input channel {int} another {int} samples later")
	public void carryLater(int channel, int later) {
		cable.carry(channel);
		world.device().setLatency(world.device().getRealRoundTrip() + later, 0);
		world.device().reportInputLatency(900);
	}

	@Given("the input latency is {int} samples longer when the audio device is opened again")
	public void longerWhenOpenedAgain(int samples) {
		longer = samples;
	}

	@Given("there is no audio device")
	public void noAudioDevice() {
		inputChannels = -1;
	}

	@Given("the audio device opened without inputs")
	public void withoutInputs() {
		inputChannels = 0;
	}

	@Given("the song is playing")
	public void theSongIsPlaying() {
		open();
		MidiPlayer.getInstance(world.fixture().context).setRunning(true);
	}

	@Given("I am practising")
	public void practising() throws TGPracticeRefusal {
		TGPracticeUnderWay.getInstance(world.fixture().context).begin(TGPracticeSession.start(new TGPracticeSettings(), world.song()).course(1, header -> 0));
	}

	// live, on the Test Interface, the offset set before being its devices' own; once
	private void open() {
		if (rig == null) {
			rig = new CalibrationRig(world.fixture().context, cable, world.device());
			strummer.hangOn(rig);
			int offset = world.session().getRecordingOffset();
			if (inputChannels >= 0) {
				rig.open(inputChannels);
				openings = rig.getBackend().countOpenings();
				if (offset != 0) {
					TGLiveAudio.getInstance(world.fixture().context).useRecordingOffset(offset);
				}
				TGLiveAudio.getInstance(world.fixture().context).play(world.synthesizer());
			}
		}
	}

	private TGCalibration calibration() {
		return rig.getCalibration();
	}

	@Given("a calibration is under way")
	public void begin() {
		open();
		refusal = calibration().begin();
		assertEquals(Optional.empty(), refusal);
	}

	private void measure(IntConsumer heard) throws InterruptedException {
		finding = null;
		assertTrue(calibration().measure(way, heard, found -> finding = found), "it measures");
		for (Thread thread : world.threads().run()) {
			thread.join();
		}
	}

	@Given("I have calibrated the recording offset")
	@When("I calibrate the recording offset")
	public void calibrate() throws InterruptedException {
		begin();
		measure(heard -> { });
		assertNotNull(finding, "it found something, or nothing and why");
	}

	@When("I calibrate the recording offset again")
	public void calibrateAgain() throws InterruptedException {
		openings = rig.getBackend().countOpenings();
		measure(heard -> { });
	}

	@When("I use what it found")
	public void use() {
		calibration().use();
		end();
	}

	@When("I leave what it found")
	public void leave() {
		end();
	}

	@Given("I have calibrated the recording offset and used what it found")
	@When("I calibrate the recording offset and use what it found")
	public void calibrateAndUse() throws InterruptedException {
		calibrate();
		use();
	}

	@When("I stop a calibration after {int} clicks")
	public void stopAfter(int clicks) throws InterruptedException {
		begin();
		int[] counted = {0};
		measure(heard -> {
			counted[0] = heard;
			if (heard == clicks) {
				end();
			}
		});
		assertEquals(clicks, counted[0], "clicks heard");
		assertNull(finding, "it told what it found");
		calibration().use();
	}

	private void end() {
		calibration().end(() -> { });
		world.session().setDevice(world.device());
	}

	@After("@calibration")
	public void close() {
		TGLiveAudio.getInstance(world.fixture().context).close();
	}

	@When("I try to calibrate the recording offset")
	public void tryToCalibrate() {
		open();
		refusal = calibration().begin();
	}

	private static int samples(double milliseconds) {
		return (int) Math.round(milliseconds * TestInterface.SAMPLE_RATE / 1000);
	}

	@Given("I hit the strings on each click on input channel {int}")
	public void hit(int channel) {
		hitLate(0, channel);
	}

	// negative: early
	@Given("I hit the strings {double} ms after each click on input channel {int}")
	public void hitLate(double milliseconds, int channel) {
		strummer.strum(channel, click -> OptionalInt.of(samples(milliseconds)));
	}

	// by turns before and after it
	@Given("I hit the strings up to {double} ms off each click on input channel {int}")
	public void hitUnevenly(double milliseconds, int channel) {
		strummer.strum(channel, click -> OptionalInt.of(samples(milliseconds * (click % 5 - 2) / 2)));
	}

	@Given("I hit the strings on each click on input channel {int}, but {int} of them {int} ms late")
	public void hitSomeLate(int channel, int late, int milliseconds) {
		strummer.strum(channel, click -> OptionalInt.of(click < late ? samples(milliseconds) : 0));
	}

	@Given("I hit the strings on each click on input channel {int}, but miss {int} of them")
	public void missSome(int channel, int missed) {
		strummer.strum(channel, click -> click < missed ? OptionalInt.empty() : OptionalInt.of(0));
	}

	@When("I calibrate the recording offset by playing along")
	public void playAlong() throws InterruptedException {
		way = TGCalibrationWay.PLAY_ALONG;
		calibrate();
	}

	@Then("the calibration heard {int} of my 16 hits on input channel {int}")
	public void heardHits(int heard, int channel) {
		assertSaid(0, heard + " of 16 hits heard on input " + channel + ".");
	}

	@Then("the calibration says half of my hits were within {double} ms")
	public void evenness(double milliseconds) {
		assertSaid(2, "Half of your hits were within " + milliseconds + " ms of that. It includes how early or late you tend to play.");
	}

	// 4 to give the tempo, 16 to hit
	@Then("the audio device sounded {int} clicks")
	public void sounded(int clicks) {
		assertEquals(clicks, rig.countClicks());
	}

	@Then("the calibration is refused, because {string}")
	public void refused(String reason) {
		assertEquals(reason, refusal.map(Object::toString).orElse("not refused"));
		assertFalse(calibration().isUnderWay());
	}

	@Then("no click was played")
	public void noClickWasPlayed() {
		world.device().release();
		rig.run(20);
		assertEquals(0, rig.countClicks());
	}

	private void assertSaid(int line, String said) {
		assertEquals(said, finding.say().get(line));
	}

	@Then("the calibration heard {int} of 16 clicks on input channel {int}")
	public void heard(int heard, int channel) {
		assertSaid(0, heard + " of 16 clicks heard on input " + channel + ".");
	}

	@Then("the calibration found a recording offset of {int} samples within {int} sample(s)")
	public void found(int samples, int within) {
		assertTrue(finding.isFound(), finding.toString());
		assertEquals(samples, finding.getRecordingOffset().getAsInt(), within);
	}

	@Then("the calibration says my takes were landing {double} ms {word}")
	public void landing(double milliseconds, String way) {
		assertSaid(1, "Your takes were landing " + milliseconds + " ms " + way + ".");
	}

	@Then("^the calibration says (my takes were landing in time|the delay is steady)$")
	public void allIsWell(String what) {
		boolean delay = what.equals("the delay is steady");
		assertSaid(delay ? 2 : 1, delay ? "The delay stayed the same when the audio device was opened again." : "Your takes already land in time.");
	}

	@Then("the calibration warns that the delay changed by {double} ms between openings")
	public void unsteady(double milliseconds) {
		String warned = finding.say().get(2);
		assertTrue(warned.startsWith("The delay changed by " + milliseconds + " ms when the audio device was opened again"), warned);
	}

	@Then("the calibration found nothing, because {string}")
	public void foundNothing(String reason) {
		assertEquals("nothing: " + reason, finding.toString());
	}

	@Then("what it found can be used")
	public void canBeUsed() {
		calibration().use();
		assertEquals(finding.getRecordingOffset(), OptionalInt.of(world.session().getRecordingOffset()));
	}

	@Then("what it found cannot be used")
	public void cannotBeUsed() {
		assertFalse(finding.isFound());
		calibration().use();
	}

	@Then("the loudest click it played was at {int} dBFS")
	public void loudest(int level) {
		assertEquals(level, rig.getLoudest(), 0.1);
	}

	@Then("the audio device is open")
	public void isOpen() {
		assertTrue(TGLiveAudio.getInstance(world.fixture().context).isOpen());
	}

	@Then("there is nothing new to undo")
	public void nothingToUndo() {
		assertEquals(world.rememberedUndoHistory().size() + 1, world.undoHistory().size());
	}

	// 8 counted each time the device opened, after one that found how loud they must be
	@Then("the audio device sounded each click once")
	public void eachClickOnce() {
		assertEquals(17, rig.countClicks());
	}

	// what the player plays on its input sounds, the cable gone and the calibration ended
	@Then("track {int} is monitored again")
	public void isMonitoredAgain(int number) {
		cable.carry(0);
		calibration().end(() -> { });
		world.device().play(1, sample -> 0.5 * Math.sin(2 * Math.PI * 440 * sample / TestInterface.SAMPLE_RATE));
		int before = rig.getBackend().getStream().getPlayed()[0].length;
		rig.run(100);
		float[] played = rig.getBackend().getStream().getPlayed()[0];
		assertTrue(Meters.level(played, before + 20 * 512, played.length, 440, TestInterface.SAMPLE_RATE) > 0.1, "the input does not sound");
	}

	@Given("the recording offset was never set")
	public void neverSet() {
		open();
		assertEquals(0, world.session().getRecordingOffset());
	}

	@Given("I have calibrated and used a recording offset of {int} samples")
	public void calibratedAndUsed(int samples) throws InterruptedException {
		cable.carry(1);
		calibrateAndUse();
		assertEquals(samples, world.session().getRecordingOffset());
	}

	// what either window shows: the input question the app's live audio itself, the Recording window its status
	private void assertOffered(String offer, boolean offered) {
		assertEquals("offers calibration".equals(offer), offered);
	}

	@Then("^the Recording window (offers calibration|does not mention calibration)$")
	public void recordingWindow(String offer) {
		open();
		if (inputChannels < 0) {
			world.session().setDevice(null);
		}
		assertOffered(offer, TGAudioStatus.of(world.fixture().context).needsCalibration());
	}

	@When("I record for the first time on the audio device")
	public void recordForTheFirstTime() {
		open();
		rig.giveToSession(world.session());
		firstRecording = new FirstRecording(world);
		firstRecording.press();
	}

	@Given("^the input question (offers calibration|does not mention calibration)$")
	public void inputQuestion(String offer) {
		if (firstRecording == null) {
			recordForTheFirstTime();
		}
		assertTrue(firstRecording.isAsked(), "it asks which input");
		assertOffered(offer, TGLiveAudio.getInstance(world.fixture().context).needsCalibration());
	}

	@Then("the input question no longer mentions calibration")
	public void inputQuestionNoLonger() {
		inputQuestion("does not mention calibration");
	}

	@When("I choose input channel {int}")
	public void chooseInput(int channel) throws InterruptedException {
		firstRecording.choose(channel);
	}

	@Then("TuxGuitar is recording from input channel {int}")
	public void isRecordingFrom(int channel) {
		assertEquals(Collections.singletonList(channel), firstRecording.getRecorded());
	}

	@Then("TuxGuitar is not recording")
	public void isNotRecording() {
		assertEquals(Collections.emptyList(), firstRecording.getRecorded());
	}

	@When("I try to play the song")
	public void tryToPlay() {
		world.fixture().actionContext.setAttribute(TGPlayAction.ATTRIBUTE_RENDER, null);
		world.attempt(new TGPlayAction(world.fixture().context));
	}

	@Then("the song does not play")
	public void doesNotPlay() {
		assertNull(world.fixture().actionContext.getAttribute(TGPlayAction.ATTRIBUTE_RENDER));
	}

	@Then("the calibration goes on")
	public void goesOn() {
		assertTrue(calibration().isUnderWay());
	}
}
