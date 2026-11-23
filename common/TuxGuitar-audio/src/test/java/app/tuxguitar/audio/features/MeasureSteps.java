package app.tuxguitar.audio.features;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Collectors;

import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.scoring.TGExpectedNote;
import app.tuxguitar.audio.scoring.TGExpectedNotes;
import app.tuxguitar.audio.scoring.TGFinePitch;
import app.tuxguitar.audio.scoring.TGPlayedNote;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.song.models.TGTake;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps of measuring the real note detector (MeasureDetector, src/test/resources/measure; not a specification): it
 * hears a take, its pitch shifted by so many cents (the take's samples read at a rate that many cents higher, so its
 * times shrink by as much: they are scaled back), and how well it heard the tab track is written to
 * target/detector-accuracy.txt.
 */
public class MeasureSteps {

	private final AudioWorld world;
	private final DetectorSteps detector;
	private TGTake take;
	private List<TGPlayedNote> heard;
	private double shift;

	public MeasureSteps(AudioWorld world, DetectorSteps detector) {
		this.world = world;
		this.detector = detector;
	}

	// as scoring hears it: the note detector, then the fine pitch of its contour notes (the expected notes' times shrunk
	// as the take's are)
	@When("the note detector hears take {int} of track {int} against track {int}, shifted by {int} cents")
	public void hears(int number, int track, int tab, int cents) throws TGScoringRefusal {
		take = TGTakes.find(world.track(track), number);
		shift = cents;
		double ratio = Math.pow(2, cents / 1200.0);
		int rate = (int) Math.round(take.getSampleRate() * ratio);
		float[] samples = AudioWorld.samples(take);
		List<TGExpectedNote> expected = TGExpectedNotes.of(world.track(tab), TGTakePlacement.of(world.track(track), take)).stream()
			.map(note -> new TGExpectedNote(note.getNote(), note.getStart() / ratio, note.getLength() / ratio, java.util.EnumSet.noneOf(TGExpectedNote.Rule.class), TGExpectedNote.Bend.NONE, 0)).collect(Collectors.toList());
		long started = System.nanoTime();
		List<TGPlayedNote> shifted = TGFinePitch.refine(samples, rate, expected, detector.install().load().detect(samples, rate));
		System.out.printf("heard %.1f s in %d ms%n", take.countSamples() / (double) take.getSampleRate(), (System.nanoTime() - started) / 1000000);
		heard = shifted.stream().map(note -> new TGPlayedNote(note.getStart() * ratio, note.getEnd() * ratio, new double[] {note.getPitch()}, note.getLoudness(), note.isContour())).collect(Collectors.toList());
	}

	// the pitch of the take from 0.2 s to 0.7 s, in cents (A4 = 6900): the autocorrelation's highest peak between 70 Hz
	// and 1200 Hz, read between lags by a parabola
	@Then("the pitch of take {int} of track {int} is written as {string}")
	public void pitchWritten(int number, int track, String label) throws IOException {
		TGTake measured = TGTakes.find(world.track(track), number);
		float[] samples = AudioWorld.samples(measured);
		int rate = measured.getSampleRate();
		double[] correlation = java.util.stream.IntStream.range(0, rate / 70 + 2).mapToDouble(lag -> correlation(samples, rate / 5, rate / 2, lag)).toArray();
		int best = java.util.stream.IntStream.range(rate / 1200 + 1, correlation.length - 1).boxed().max((a, b) -> Double.compare(correlation[a], correlation[b])).get();
		double peak = best + 0.5 * (correlation[best - 1] - correlation[best + 1]) / (correlation[best - 1] - 2 * correlation[best] + correlation[best + 1]);
		write(String.format(java.util.Locale.ROOT, "%s: %.1f Hz, %.1f cents", label, rate / peak, 6900 + 1200 * Math.log(rate / peak / 440) / Math.log(2)));
	}

	// the sum of the samples from the first, so many, each times the one so many later
	private static double correlation(float[] samples, int from, int length, int lag) {
		return java.util.stream.IntStream.range(from, from + length).mapToDouble(index -> samples[index] * samples[index + lag]).sum();
	}

	private static void write(String line) throws IOException {
		System.out.println(line);
		Files.write(Paths.get("target", "detector-accuracy.txt"), (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	@Then("how well it heard track {int} of take {int} of track {int} is written as {string}")
	public void written(int tab, int number, int track, String label) throws IOException {
		TGTakePlacement placement = TGTakePlacement.of(world.track(track), take);
		write(label + ": " + new DetectorAccuracy(TGExpectedNotes.of(world.track(tab), placement), heard, shift).read());
	}
}
