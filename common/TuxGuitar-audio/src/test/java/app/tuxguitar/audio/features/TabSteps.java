package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.note.TGChangeNoteAction;
import app.tuxguitar.editor.undo.impl.measure.TGUndoableMeasureGenericController;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;
import app.tuxguitar.song.models.effects.TGEffectTremoloPicking;
import app.tuxguitar.song.models.effects.TGEffectTrill;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;

/**
 * Steps that write the tab of a track: what it holds (the README's tab reading), a note's effects, a beat strummed, a
 * measure's triplet feel, taking a measure's notes away, and adding named tracks.
 */
public class TabSteps {

	private static final Pattern MEASURE = Pattern.compile("m(\\d+): (.+)");
	private static final Pattern BEAT = Pattern.compile("([whqes]) (.+)");
	private static final Pattern NOTE = Pattern.compile("(\\d+):(\\d+)((?: tied| natural harmonic)*)");
	private static final Map<String, Integer> DURATIONS = Map.of("w", TGDuration.WHOLE, "h", TGDuration.HALF, "q", TGDuration.QUARTER,
		"e", TGDuration.EIGHTH, "s", TGDuration.SIXTEENTH);
	private static final Pattern ON = Pattern.compile("m(\\d+)b(\\d+)");

	private final AudioWorld world;
	private final ChannelSteps channels;
	private final Map<String, Consumer<TGNote>> effects = new LinkedHashMap<String, Consumer<TGNote>>();

	public TabSteps(AudioWorld world, ChannelSteps channels) {
		this.world = world;
		this.channels = channels;
		TGFactory factory = world.fixture().songManager.getFactory();
		this.effects.put("a dead note", note -> note.getEffect().setDeadNote(true));
		this.effects.put("a ghost note", note -> note.getEffect().setGhostNote(true));
		this.effects.put("palm mute", note -> note.getEffect().setPalmMute(true));
		this.effects.put("staccato", note -> note.getEffect().setStaccato(true));
		this.effects.put("let ring", note -> note.getEffect().setLetRing(true));
		this.effects.put("a slide", note -> note.getEffect().setSlide(true));
		this.effects.put("vibrato", note -> note.getEffect().setVibrato(true));
		this.effects.put("a hammer-on", note -> note.getEffect().setHammer(true));
		this.effects.put("a full bend", note -> note.getEffect().setBend(fullBend(factory)));
		this.effects.put("a full bend and vibrato", note -> {
			note.getEffect().setBend(fullBend(factory));
			note.getEffect().setVibrato(true);
		});
		this.effects.put("a trill with fret 3", note -> note.getEffect().setTrill(trill(factory, 3)));
		this.effects.put("tremolo picking", note -> note.getEffect().setTremoloPicking(tremoloPicking(factory)));
		this.effects.put("a grace note at fret 4 before it", note -> note.getEffect().setGrace(grace(factory, 4)));
	}

	// the bend editor's "Bend" preset: up a full bend (a whole tone) from the note's start to its middle, then held
	private static TGEffectBend fullBend(TGFactory factory) {
		TGEffectBend bend = factory.newEffectBend();
		bend.addPoint(0, 0);
		bend.addPoint(6, TGEffectBend.SEMITONE_LENGTH * 4);
		bend.addPoint(12, TGEffectBend.SEMITONE_LENGTH * 4);
		return bend;
	}

	private static TGEffectTrill trill(TGFactory factory, int fret) {
		TGEffectTrill trill = factory.newEffectTrill();
		trill.setFret(fret);
		trill.getDuration().setValue(TGDuration.SIXTEENTH);
		return trill;
	}

	private static TGEffectTremoloPicking tremoloPicking(TGFactory factory) {
		TGEffectTremoloPicking picking = factory.newEffectTremoloPicking();
		picking.getDuration().setValue(TGDuration.SIXTEENTH);
		return picking;
	}

	private static TGEffectGrace grace(TGFactory factory, int fret) {
		TGEffectGrace grace = factory.newEffectGrace();
		grace.setFret(fret);
		return grace;
	}

	// "m1: q 1:0, q 1:2 | m3: w 6:0 5:2": each measure named holds those beats, one after the other, and nothing else
	@Given("track {int} holds {string}")
	public void holds(int number, String tab) {
		TGTrack track = world.track(number);
		for (String text : tab.split(" \\| ")) {
			Matcher measure = MEASURE.matcher(text);
			assertTrue(measure.matches(), text);
			this.measure(track.getMeasure(Integer.parseInt(measure.group(1)) - 1), measure.group(2));
		}
	}

	private void measure(TGMeasure measure, String beats) {
		measure.getBeats().clear();
		long at = measure.getStart();
		for (String text : beats.split(", ")) {
			at += this.beat(measure, at, text);
		}
	}

	// the beat at the tick, its notes; how long it lasts
	private long beat(TGMeasure measure, long at, String text) {
		Matcher beat = BEAT.matcher(text);
		assertTrue(beat.matches(), text);
		TGBeat added = world.fixture().songManager.getFactory().newBeat();
		added.setPreciseStart(TGDuration.toPreciseTime(at));
		TGVoice voice = added.getVoice(0);
		voice.setEmpty(false);
		voice.getDuration().setValue(DURATIONS.get(beat.group(1)));
		world.fixture().songManager.getMeasureManager().addBeat(measure, added);
		Matcher note = NOTE.matcher(beat.group(2));
		while (note.find()) {
			this.note(added, note);
		}
		return voice.getDuration().getTime();
	}

	// "1:0", "1:0 tied", "6:12 natural harmonic"
	private void note(TGBeat beat, Matcher note) {
		TGNote written = world.fixture().note(beat, Integer.parseInt(note.group(1)), Integer.parseInt(note.group(2)));
		written.setTiedNote(note.group(3).contains("tied"));
		if (note.group(3).contains("natural harmonic")) {
			written.getEffect().setHarmonic(naturalHarmonic());
		}
	}

	private TGEffectHarmonic naturalHarmonic() {
		TGEffectHarmonic harmonic = world.fixture().songManager.getFactory().newEffectHarmonic();
		harmonic.setType(TGEffectHarmonic.TYPE_NATURAL);
		return harmonic;
	}

	// "a dead note", "a full bend", "a grace note at fret 4 before it", ... on the note of the beat on the string
	@Given("track {int}'s note on {word} string {int} has {}")
	public void hasEffect(int number, String beat, int string, String effect) {
		TGNote note = this.note(world.track(number), beat, string);
		this.effects.get(effect).accept(note);
		TGNoteEffect effects = note.getEffect();
		assertTrue(effects.hasAnyEffect(), effect);
	}

	// the note of the track's beat at "m1b2" on the string; none when there is none
	TGNote noteOn(int number, String beat, int string) {
		TGBeat found = this.beat(world.track(number), beat);
		return (found == null ? null : found.getVoice(0).getNotes().stream().filter(note -> note.getString() == string).findFirst().orElse(null));
	}

	private TGNote note(TGTrack track, String beat, int string) {
		return this.beat(track, beat).getVoice(0).getNotes().stream().filter(note -> note.getString() == string).findFirst().get();
	}

	// the beat at "m3b1"
	private TGBeat beat(TGTrack track, String beat) {
		Matcher on = ON.matcher(beat);
		assertTrue(on.matches(), beat);
		TGMeasure measure = track.getMeasure(Integer.parseInt(on.group(1)) - 1);
		long start = measure.getStart() + (Integer.parseInt(on.group(2)) - 1) * measure.getTimeSignature().getDenominator().getTime();
		return world.fixture().songManager.getMeasureManager().getBeat(measure, start);
	}

	// as the app changes a note's fret: entering the fret on its string where its beat is, one undo step for its measure
	@Given("I have changed track {int}'s note on {word} string {int} to fret {int}")
	@When("I change track {int}'s note on {word} string {int} to fret {int}")
	public void changeTheFret(int number, String at, int string, int fret) {
		TGTrack track = world.track(number);
		TGBeat beat = this.beat(track, at);
		TGNote note = this.note(track, at, string);
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, track);
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_MEASURE, beat.getMeasure());
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_BEAT, beat);
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_VOICE, beat.getVoice(0));
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_STRING, track.getString(string));
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_POSITION, beat.getStart());
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_FRET, fret);
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_VELOCITY, note.getVelocity());
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_DURATION, beat.getVoice(0).getDuration().clone(world.fixture().songManager.getFactory()));
		world.executeUndoable(new TGChangeNoteAction(world.fixture().context), new TGUndoableMeasureGenericController());
		assertTrue(world.succeeded(), "changed");
	}

	// as the stroke dialog strums by default: a stroke of a sixteenth
	@Given("track {int}'s beat {word} is strummed {word}")
	public void strummed(int number, String beat, String direction) {
		TGBeat strummed = this.beat(world.track(number), beat);
		strummed.getStroke().setDirection(direction.equals("down") ? TGStroke.STROKE_DOWN : TGStroke.STROKE_UP);
		strummed.getStroke().setValue(TGDuration.SIXTEENTH);
	}

	@Given("measure {int} has a triplet feel of {word}")
	public void tripletFeel(int measure, String of) {
		world.song().getMeasureHeader(measure - 1).setTripletFeel(of.equals("eighths") ? TGMeasureHeader.TRIPLET_FEEL_EIGHTH : TGMeasureHeader.TRIPLET_FEEL_SIXTEENTH);
	}

	@Given("I have removed the notes of measure {int} of track {int}")
	public void removeTheNotes(int measure, int number) {
		world.track(number).getMeasure(measure - 1).getBeats().clear();
	}

	@Given("I have added a guitar track named {string}")
	public void addANamedGuitarTrack(String name) {
		channels.haveAddedAGuitarTrackOnAChannelOfItsOwn();
		world.lastTrack().setName(name);
	}
}
