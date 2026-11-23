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
 * (Normal until another is chosen), which the app keeps in its settings, not in the song; the note detector; the
 * question which tab track to score against, and the track chosen last. Scoring a take hears it with the note detector,
 * judges what it hears against the tab track's expected notes where the take is, and keeps the result with the take
 * on its audio track (in one place: keep).
 */
public final class TGTakeScoring {

	private static final TGLog LOG = TGLog.get(TGTakeScoring.class);

	private volatile boolean on;
	private volatile TGScoringPreset preset = TGScoringPreset.NORMAL;
	private volatile TGNoteDetector detector;
	private volatile TGScoringQuestion question = TGScoringQuestion.DECLINE;
	private volatile Clock clock = Clock.systemDefaultZone();
	private volatile TGTrack chosenLast;

	public static TGTakeScoring getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGTakeScoring.class.getName(), created -> new TGTakeScoring());
	}

	public boolean isOn() {
		return this.on;
	}

	public void setOn(boolean on) {
		this.on = on;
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

	// scores the take of the audio track against the tab track, with the preset, and keeps the result (it replaces the
	// one the take had); refused when the tab track has no notes where the take is, or there is no note detector
	public TGTakeScore score(TGTrack track, TGTake take, TGTrack tab) throws TGScoringRefusal {
		TGTakePlacement placement = TGTakePlacement.of(track, take);
		List<TGExpectedNote> expected = TGExpectedNotes.of(tab, placement);
		if (expected.isEmpty()) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_NOTES, tab.getNumber(), take.getNumber());
		}
		TGNoteDetector detector = this.detector;
		if (detector == null) {
			throw TGScoringRefusal.of(TGScoringRefusal.NO_DETECTOR);
		}
		TGScoringPreset preset = this.preset;
		TGJudgement judgement = TGJudge.judge(expected, detector.detect(mono(take), take.getSampleRate()), preset);
		TGTakeScore score = new TGTakeScore(tab.getNumber(), preset.getName(), this.clock.millis(), judgement.getTuning(), judgement.getVerdicts(), extraNotes(placement, judgement));
		keep(track, take, score);
		return score;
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

	// the one place a take's result is kept with it
	private static void keep(TGTrack track, TGTake take, TGTakeScore score) {
		track.setTakeScore(take, score);
	}

	// when scoring my takes is on: the takes a recording made (on each armed track, those numbered from the number given
	// on), oldest first, each scored on its own against the tab track chosen once (not asked when it made none); a take
	// that cannot be scored is left unscored
	public void scoreRecording(TGSong song, Map<TGTrack, Integer> firstTakes) {
		List<TGTake> made = new ArrayList<TGTake>();
		List<TGTrack> on = new ArrayList<TGTrack>();
		firstTakes.forEach((track, first) -> TGTakes.list(track).stream().map(TGTakeSpan::getTake).filter(take -> take.getNumber() >= first).forEach(take -> {
			made.add(0, take);
			on.add(0, track);
		}));
		TGTrack tab = (this.on && !made.isEmpty() ? this.tabTrackOf(song) : null);
		for (int index = 0; index < made.size() && tab != null; index++) {
			this.scoreQuietly(on.get(index), made.get(index), tab);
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

	private void scoreQuietly(TGTrack track, TGTake take, TGTrack tab) {
		try {
			this.score(track, take, tab);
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
