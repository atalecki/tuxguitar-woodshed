package app.tuxguitar.audio.scoring;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.ObjDoubleConsumer;

import app.tuxguitar.audio.TGTakeSpan;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Scoring takes against the tab, one per TuxGuitar: the setting scoring my takes (off until turned on) and its preset
 * (Normal until another is chosen), which TuxGuitar's settings remember (TGScoringSettings, told each change), not the
 * song; the note detector, given or installed (TuxGuitar's install until another is given) and the offer to download it
 * (declined until the app asks); the question which tab track to score against, and the track chosen last. Turning
 * scoring on goes through the install check: refused on a computer the note detector does not run on; on with a note
 * detector given or installed, else once I accept the offer to download it and it installs. When TuxGuitar starts, it
 * is on quietly: only with a note detector given or installed, offering nothing.
 *
 * Scoring is in two parts (README, Scoring in the background): preparing a take (prepare, where the song is edited) reads
 * the tab track's expected notes where it is into a TGScoringTask; scoring the tasks (score, anywhere) hears each with
 * the note detector (the installed one is loaded the first time, after the same check) and judges it, giving results
 * kept later (TGScoredTake).
 */
public final class TGTakeScoring {

	private static final TGLog LOG = TGLog.get(TGTakeScoring.class);

	private volatile boolean on;
	private volatile TGScoringPreset preset = TGScoringPreset.NORMAL;
	private volatile TGNoteDetector detector;
	private volatile TGDetectorInstall install = TGDetectorInstall.production();
	private volatile TGDetectorOffer offer = TGDetectorOffer.DECLINE;
	private volatile TGComputer computer = TGComputer.current();
	private volatile TGScoringQuestion question = TGScoringQuestion.DECLINE;
	private volatile Clock clock = Clock.systemDefaultZone();
	private volatile Consumer<TGScoringSettings> remembered = settings -> {
	};
	private volatile TGTrack chosenLast;
	// the moment the take scored last was scored at
	private final AtomicLong scoredLast = new AtomicLong(Long.MIN_VALUE);

	public static TGTakeScoring getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTakeScoring.class.getName(), created -> new TGTakeScoring());
	}

	public boolean isOn() {
		return this.on;
	}

	// on once there is a note detector: one given, or the one installed; when it is not installed (or is damaged), only
	// once I accept the offer to download it and it installs; refused, saying why, when that download fails. Remembered,
	// on or off, either way
	public void turnOn() throws TGScoringRefusal {
		try {
			this.on = this.prepareDetector();
		} finally {
			this.remember();
		}
	}

	// whether there is a note detector, got as turning on gets it (offered, downloaded); scoring my takes stays as it is
	public boolean prepareDetector() throws TGScoringRefusal {
		return (this.detector != null || this.installed());
	}

	public void turnOff() {
		this.on = false;
		this.remember();
	}

	// as TuxGuitar starts, with the settings it remembers: their preset, and on when they say so and there is a note
	// detector given or installed (nothing offered, nothing downloaded)
	public void start(TGScoringSettings settings) {
		this.preset = settings.getPreset();
		this.on = (settings.isOn() && this.isReady());
	}

	// a note detector given, or installed on a computer it runs on (nothing offered, nothing downloaded)
	public boolean isReady() {
		return (this.detector != null || (this.isAvailable() && this.install.state() == TGDetectorState.INSTALLED));
	}

	// whether the note detector runs on this computer (it can be installed here)
	public boolean isAvailable() {
		return this.computer.runsTheDetector();
	}

	public TGScoringPreset getPreset() {
		return this.preset;
	}

	public void setPreset(TGScoringPreset preset) {
		this.preset = preset;
		this.remember();
	}

	// what TuxGuitar's settings are told each time scoring my takes or its preset changes
	public void setRemembered(Consumer<TGScoringSettings> remembered) {
		this.remembered = remembered;
	}

	private void remember() {
		this.remembered.accept(new TGScoringSettings(this.on, this.preset));
	}

	public void setDetector(TGNoteDetector detector) {
		this.detector = detector;
	}

	public void setInstall(TGDetectorInstall install) {
		this.install = install;
	}

	public void setOffer(TGDetectorOffer offer) {
		this.offer = offer;
	}

	// the computer the note detector would run on
	public void setComputer(TGComputer computer) {
		this.computer = computer;
	}

	// whether the note detector is installed, once I accept the offer to download it when it is not (or is damaged);
	// refused on a computer it does not run on, before anything is offered
	private boolean installed() throws TGScoringRefusal {
		if (!this.isAvailable()) {
			throw TGScoringRefusal.of(TGScoringRefusal.UNSUPPORTED);
		}
		TGDetectorState state = this.install.state();
		return (state == TGDetectorState.INSTALLED || this.downloaded(state));
	}

	private boolean downloaded(TGDetectorState state) throws TGScoringRefusal {
		if (!this.offer.accept(this.install.offer(state))) {
			return false;
		}
		this.install.install(this.offer.watch());
		return true;
	}

	// the note detector to hear with: the one given, else the one installed, loaded the first time; refused when there
	// is none (not installed, and I decline the offer)
	private TGNoteDetector detector() throws TGScoringRefusal {
		if (this.detector == null && this.installed()) {
			this.detector = this.install.load();
		}
		if (this.detector == null) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_DETECTOR);
		}
		return this.detector;
	}

	public void setQuestion(TGScoringQuestion question) {
		this.question = question;
	}

	// what tells when a take was scored
	public void setClock(Clock clock) {
		this.clock = clock;
	}

	// the tracks a take can be scored against: those that are neither audio nor drum tracks, in the song's order
	public static List<TGTrack> tabTracks(TGSong song) {
		List<TGTrack> tracks = new ArrayList<TGTrack>();
		Iterator<TGTrack> all = song.getTracks();
		while (all.hasNext()) {
			TGTrack track = all.next();
			if (!track.isAudio() && !track.isPercussion()) {
				tracks.add(track);
			}
		}
		return tracks;
	}

	// the song's tab track when it has one only, none when it has several to choose from; refused when it has none
	public static Optional<TGTrack> onlyTabTrack(TGSong song) throws TGScoringRefusal {
		List<TGTrack> tracks = tabTracks(song);
		if (tracks.isEmpty()) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_TAB_TRACK);
		}
		return (tracks.size() == 1 ? Optional.of(tracks.get(0)) : Optional.empty());
	}

	// the tab track to score against, given to the answer: the only one, at once, without asking; of several, the one I
	// choose (nothing follows when I decline), the one I chose last offered first (else the first); refused when there is
	// none
	public void chooseTabTrack(TGSong song, TGScoringAnswer answer) throws TGScoringRefusal {
		Optional<TGTrack> only = onlyTabTrack(song);
		if (only.isPresent()) {
			answer.chosen(only.get());
			return;
		}
		List<TGTrack> tracks = tabTracks(song);
		this.question.ask(tracks, (tracks.contains(this.chosenLast) ? this.chosenLast : tracks.get(0)), chosen -> {
			this.chosenLast = chosen;
			answer.chosen(chosen);
		});
	}

	// what scoring the take of the audio track against the tab track with the preset needs, read from the song now;
	// refused when the tab track has no notes where the take is
	public TGScoringTask prepare(TGTrack track, TGTake take, TGTrack tab) throws TGScoringRefusal {
		return this.prepare(track.getNumber(), take, TGTakePlacement.of(track, take), tab);
	}

	// the same, of a take of the audio track (its number) placed so in the song, whether or not the track holds it (a
	// practice session's, before it is kept)
	public TGScoringTask prepare(int track, TGTake take, TGTakePlacement placement, TGTrack tab) throws TGScoringRefusal {
		List<TGExpectedNote> expected = TGExpectedNotes.of(tab, placement);
		if (expected.isEmpty()) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_NOTES, tab.getNumber(), take.getNumber());
		}
		return new TGScoringTask(track, take, tab.getNumber(), this.preset, expected, placement.copy(), TGTabChange.digests(placement, expected), tabs(tab, placement));
	}

	// the digest of the tab of each measure the take holds, on its own (TGTabDigest), by measure number
	private static Map<Integer, String> tabs(TGTrack tab, TGTakePlacement placement) {
		Map<Integer, String> tabs = new LinkedHashMap<Integer, String>();
		for (int placed = 0; placed < placement.count(); placed++) {
			tabs.put(placement.getHeader(placed).getNumber(), TGTabDigest.of(tab, tab.getMeasure(placement.indexOf(placed))));
		}
		return tabs;
	}

	// each task heard and judged, in turn, with the note detector (found once: the installed one loaded the first time,
	// offering its download when it is not installed), each scored at a moment of its own (the clock's then, see moment); told, as it goes, which
	// take is heard and how far the tasks have got (a share from 0 to 1: each task an equal share, done as far as the
	// note detector says it has heard it); refused when there is no note detector
	public List<TGScoredTake> score(List<TGScoringTask> tasks, ObjDoubleConsumer<TGTake> progress) throws TGScoringRefusal {
		TGNoteDetector heard = this.detector();
		List<TGScoredTake> scored = new ArrayList<TGScoredTake>();
		for (int index = 0; index < tasks.size(); index++) {
			TGScoringTask task = tasks.get(index);
			double done = index;
			progress.accept(task.getTake(), done / tasks.size());
			scored.add(task.score(heard, this.moment(), share -> progress.accept(task.getTake(), (done + share) / tasks.size())));
		}
		return scored;
	}

	// the moment a take is scored at: the clock's, but a millisecond after the take scored before it at the earliest,
	// so that no two results share a moment (the practice history knows a scored measure by its moment, its measure
	// and its tab track)
	private long moment() {
		return this.scoredLast.updateAndGet(last -> Math.max(last + 1, this.clock.millis()));
	}

	// the notes played in the take of the audio track, as scoring it against the tab track hears them: by the note
	// detector, a contour note read finely from the take where it can be (TGFinePitch); refused as scoring is
	public List<TGPlayedNote> hear(TGTrack track, TGTake take, TGTrack tab) throws TGScoringRefusal {
		return this.prepare(track, take, tab).hear(this.detector(), share -> {
		});
	}

	// when scoring my takes is on: the takes a recording made (on each armed track, those numbered from the number given
	// on), oldest first, prepared against the tab track chosen once (not asked when it made none) and given to what
	// scores them (none prepared: nothing given); a take that cannot be prepared is left unscored, as are all when there is
	// no tab track to choose
	public void scoreRecording(TGSong song, Map<TGTrack, Integer> firstTakes, Consumer<List<TGScoringTask>> scoring) {
		List<TGTake> made = new ArrayList<TGTake>();
		List<TGTrack> on = new ArrayList<TGTrack>();
		firstTakes.forEach((track, first) -> TGTakes.list(track).stream().map(TGTakeSpan::getTake).filter(take -> take.getNumber() >= first).forEach(take -> {
			made.add(0, take);
			on.add(0, track);
		}));
		if (this.on && !made.isEmpty()) {
			this.scoreQuietly(song, tab -> this.prepared(on, made, tab, scoring));
		}
	}

	private void scoreQuietly(TGSong song, TGScoringAnswer answer) {
		try {
			this.chooseTabTrack(song, answer);
		} catch (TGScoringRefusal refused) {
			LOG.info("takes not scored: " + refused.getMessage());
		}
	}

	private void prepared(List<TGTrack> on, List<TGTake> made, TGTrack tab, Consumer<List<TGScoringTask>> scoring) {
		List<TGScoringTask> tasks = new ArrayList<TGScoringTask>();
		for (int index = 0; index < made.size(); index++) {
			this.prepareQuietly(on.get(index), made.get(index), tab, tasks);
		}
		if (!tasks.isEmpty()) {
			scoring.accept(tasks);
		}
	}

	private void prepareQuietly(TGTrack track, TGTake take, TGTrack tab, List<TGScoringTask> tasks) {
		try {
			tasks.add(this.prepare(track, take, tab));
		} catch (TGScoringRefusal refused) {
			LOG.info("take " + take.getNumber() + " not scored: " + refused.getMessage());
		}
	}
}
