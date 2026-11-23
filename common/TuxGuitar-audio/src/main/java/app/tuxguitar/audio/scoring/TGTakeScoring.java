package app.tuxguitar.audio.scoring;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import app.tuxguitar.audio.TGTakeSpan;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Scoring takes against the tab, one per TuxGuitar: the setting scoring my takes (off until turned on) and its preset
 * (Normal until another is chosen), which the app keeps in its settings, not in the song; the note detector, given or
 * installed (TuxGuitar's install until another is given) and the offer to download it (declined until the app asks);
 * the question which tab track to score against, and the track chosen last. Turning scoring on goes through the install
 * check: refused on a computer the note detector does not run on; on with a note detector given or installed, else once
 * I accept the offer to download it and it installs. Scoring a take hears it with the note detector (the installed one
 * is loaded the first time, after the same check), its contour notes read finely from the take (TGFinePitch), judges
 * what it hears against the tab track's expected notes where the take is, and keeps the result with the take on its
 * audio track through the keeping given (an undo step).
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
	private volatile TGTrack chosenLast;

	public static TGTakeScoring getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTakeScoring.class.getName(), created -> new TGTakeScoring());
	}

	public boolean isOn() {
		return this.on;
	}

	// on once there is a note detector: one given, or the one installed; when it is not installed (or is damaged), only
	// once I accept the offer to download it and it installs; refused, saying why, when that download fails
	public void turnOn() throws TGScoringRefusal {
		this.on = (this.detector != null || this.installed());
	}

	public void turnOff() {
		this.on = false;
	}

	public TGScoringPreset getPreset() {
		return this.preset;
	}

	public void setPreset(TGScoringPreset preset) {
		this.preset = preset;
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
		if (!this.computer.runsTheDetector()) {
			throw TGScoringRefusal.of(TGScoringRefusal.UNSUPPORTED);
		}
		TGDetectorState state = this.install.state();
		return (state == TGDetectorState.INSTALLED || this.downloaded(state));
	}

	private boolean downloaded(TGDetectorState state) throws TGScoringRefusal {
		if (!this.offer.accept(this.install.offer(state))) {
			return false;
		}
		this.install.install();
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

	// the tab track to score against: the only one, without asking; of several, the one I choose (none when I decline),
	// the one I chose last offered first (else the first); refused when there is none
	public TGTrack chooseTabTrack(TGSong song) throws TGScoringRefusal {
		List<TGTrack> tracks = tabTracks(song);
		if (tracks.isEmpty()) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_TAB_TRACK);
		}
		if (tracks.size() == 1) {
			return tracks.get(0);
		}
		TGTrack chosen = this.question.ask(tracks, (tracks.contains(this.chosenLast) ? this.chosenLast : tracks.get(0)));
		this.chosenLast = (chosen != null ? chosen : this.chosenLast);
		return chosen;
	}

	// scores the take of the audio track against the tab track, with the preset, and keeps the result through the keeping
	// (it replaces the one the take had); refused when the tab track has no notes where the take is, or there is no note
	// detector
	public TGTakeScore score(TGTrack track, TGTake take, TGTrack tab, TGScoreKeeping keeping) throws TGScoringRefusal {
		TGTakePlacement placement = TGTakePlacement.of(track, take);
		List<TGExpectedNote> expected = this.expected(tab, placement, take);
		TGScoringPreset preset = this.preset;
		TGJudgement judgement = TGJudge.judge(expected, this.hear(take, expected), preset);
		TGTakeScore score = new TGTakeScore(tab.getNumber(), preset.getName(), this.clock.millis(), judgement.getTuning(), judgement.getVerdicts(), extraNotes(placement, judgement),
			TGTabChange.digests(placement, expected));
		keeping.keep(track, take, score);
		return score;
	}

	// the tab track's expected notes where the take is; refused when there are none
	private List<TGExpectedNote> expected(TGTrack tab, TGTakePlacement placement, TGTake take) throws TGScoringRefusal {
		List<TGExpectedNote> expected = TGExpectedNotes.of(tab, placement);
		if (expected.isEmpty()) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_NOTES, tab.getNumber(), take.getNumber());
		}
		return expected;
	}

	// the notes played in the take of the audio track, as scoring it against the tab track hears them: by the note
	// detector, a contour note read finely from the take where it can be (TGFinePitch); refused as scoring is
	public List<TGPlayedNote> hear(TGTrack track, TGTake take, TGTrack tab) throws TGScoringRefusal {
		return this.hear(take, this.expected(tab, TGTakePlacement.of(track, take), take));
	}

	private List<TGPlayedNote> hear(TGTake take, List<TGExpectedNote> expected) throws TGScoringRefusal {
		float[] mono = mono(take);
		return TGFinePitch.refine(mono, take.getSampleRate(), expected, this.detector().detect(mono, take.getSampleRate()));
	}

	// the played notes left over that start inside the take's measures, each where it starts: its measure, the beat
	// before it and how long after that beat
	static List<TGExtraNote> extraNotes(TGTakePlacement placement, TGJudgement judgement) {
		List<TGExtraNote> extras = new ArrayList<TGExtraNote>();
		for (TGPlayedNote played : judgement.getExtras()) {
			double start = played.getStart();
			if (start >= placement.start() && start < placement.end()) {
				int placed = placement.placedAt(start);
				long beat = placement.beatBefore(placed, start);
				extras.add(new TGExtraNote(placement.getHeader(placed).getNumber(), beat, TGJudge.ms(start - placement.seconds(placed, beat)), judgement.cents(played)));
			}
		}
		return extras;
	}

	// when scoring my takes is on: the takes a recording made (on each armed track, those numbered from the number given
	// on), oldest first, each scored on its own against the tab track chosen once (not asked when it made none), with the
	// note detector found once (none: all are left unscored); a take that cannot be scored is left unscored; the results
	// kept through the keeping
	public void scoreRecording(TGSong song, Map<TGTrack, Integer> firstTakes, TGScoreKeeping keeping) {
		List<TGTake> made = new ArrayList<TGTake>();
		List<TGTrack> on = new ArrayList<TGTrack>();
		firstTakes.forEach((track, first) -> TGTakes.list(track).stream().map(TGTakeSpan::getTake).filter(take -> take.getNumber() >= first).forEach(take -> {
			made.add(0, take);
			on.add(0, track);
		}));
		TGTrack tab = (this.on && !made.isEmpty() ? this.tabTrackOf(song) : null);
		boolean heard = (tab != null && this.hasDetector());
		for (int index = 0; index < made.size() && heard; index++) {
			this.scoreQuietly(on.get(index), made.get(index), tab, keeping);
		}
	}

	private TGTrack tabTrackOf(TGSong song) {
		try {
			return this.chooseTabTrack(song);
		} catch (TGScoringRefusal refused) {
			LOG.info("takes not scored: " + refused.getMessage());
			return null;
		}
	}

	// whether there is a note detector to hear with, found the first time (offering its download when it is not installed)
	private boolean hasDetector() {
		try {
			return this.detector() != null;
		} catch (TGScoringRefusal refused) {
			LOG.info("takes not scored: " + refused.getMessage());
			return false;
		}
	}

	private void scoreQuietly(TGTrack track, TGTake take, TGTrack tab, TGScoreKeeping keeping) {
		try {
			this.score(track, take, tab, keeping);
		} catch (TGScoringRefusal refused) {
			LOG.info("take " + take.getNumber() + " not scored: " + refused.getMessage());
		}
	}

	// the take mixed to mono: the mean of its sides
	static float[] mono(TGTake take) {
		float[] mono = new float[take.countSamples()];
		for (int sample = 0; sample < mono.length; sample++) {
			float sum = 0;
			for (int side = 0; side < take.countChannels(); side++) {
				sum += take.getSample(side, sample);
			}
			mono[sample] = sum / take.countChannels();
		}
		return mono;
	}
}
