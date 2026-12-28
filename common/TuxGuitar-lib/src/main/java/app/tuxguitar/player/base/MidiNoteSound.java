package app.tuxguitar.player.base;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;

/**
 * How TuxGuitar sounds a note of the tab: the key of a fret, the key a harmonic sounds, whether a grace note goes on
 * the beat, where a beat sounds and for how long under its measure's triplet feel, how a stroke delays each string, how
 * long a note sounds through its tied notes and letting ring, and staccato. MidiSequenceParser plays notes by these
 * rules; whoever must know what the player plays (scoring a take against the tab) asks them here.
 */
public final class MidiNoteSound {

	// staccato sounds this share of the note, in percent
	private static final double STACCATO_PERCENT = 50.00;
	// makes the durations a triplet feel compares and plays with
	private static final TGFactory FACTORY = new TGFactory();

	private MidiNoteSound() {
	}

	/** The measures as a sequence plays them, in order: the index of each in the track, and how far it is moved. */
	public interface PlayedMeasures {
		int count();

		int indexOf(int played);

		long moveOf(int played);
	}

	/** Where a beat sounds, in ticks of the song, and for how long. Immutable. */
	public static final class BeatTicks {
		private final long start;
		private final long duration;

		public BeatTicks(long start, long duration) {
			this.start = start;
			this.duration = duration;
		}

		public long getStart() {
			return this.start;
		}

		public long getDuration() {
			return this.duration;
		}
	}

	// key of a fret on the note's string, without transposition
	public static int fretKey(TGTrack track, TGNote note, int fret) {
		return (track.getOffset() + fret + track.getStrings().get(note.getString() - 1).getValue());
	}

	// the key the note's harmonic sounds, the note's key given: a natural harmonic sounds the harmonic of its fret, the
	// others the harmonic their data names above the key
	public static int harmonicKey(int key, TGNote note) {
		TGEffectHarmonic harmonic = note.getEffect().getHarmonic();
		if (harmonic.isNatural()) {
			return naturalHarmonicKey(key, note.getValue());
		}
		return (key + TGEffectHarmonic.NATURAL_FREQUENCIES[harmonic.getData()][1]);
	}

	private static int naturalHarmonicKey(int key, int fret) {
		for (int[] frequency : TGEffectHarmonic.NATURAL_FREQUENCIES) {
			if ((fret % 12) == (frequency[0] % 12)) {
				return ((key + frequency[1]) - fret);
			}
		}
		return key;
	}

	// whether the grace note is played on the beat (delaying its note) rather than before it: when asked, or when there
	// is no room before the note (it would start before the song)
	public static boolean isGraceOnBeat(TGEffectGrace grace, long noteStart) {
		return (grace.isOnBeat() || (noteStart - grace.getDurationTime()) < TGDuration.QUARTER_TIME);
	}

	// where the voice of the bIndex-th beat of its measure sounds and for how long: as written, but under its measure's
	// triplet feel of eighths (or sixteenths), where a pair of them is played as a triplet quarter and a triplet eighth
	public static BeatTicks played(TGVoice voice, int bIndex) {
		int tripletFeel = voice.getBeat().getMeasure().getTripletFeel();
		if (tripletFeel == TGMeasureHeader.TRIPLET_FEEL_EIGHTH) {
			return tripletFeel(voice, bIndex, TGDuration.EIGHTH, TGDuration.QUARTER_TIME);
		}
		if (tripletFeel == TGMeasureHeader.TRIPLET_FEEL_SIXTEENTH) {
			return tripletFeel(voice, bIndex, TGDuration.SIXTEENTH, (TGDuration.QUARTER_TIME / 2));
		}
		return new BeatTicks(voice.getBeat().getStart(), voice.getDuration().getTime());
	}

	// a pair of notes of the given duration value, the first one starting on a multiple of pairLength,
	// is played as a triplet quarter followed by a triplet eighth (relative to that value)
	private static BeatTicks tripletFeel(TGVoice voice, int bIndex, int value, long pairLength) {
		long bStart = voice.getBeat().getStart();
		long bDuration = voice.getDuration().getTime();
		if (!voice.getDuration().isEqual(newDuration(value))) {
			return new BeatTicks(bStart, bDuration);
		}
		long tripletTime = newTripletDuration(value).getTime();
		if ((bStart % pairLength) == 0) {
			// first time
			if (isFirstOfTripletPair(voice, bIndex, value)) {
				bDuration = (tripletTime * 2);
			}
		} else if ((bStart % (pairLength / 2)) == 0 && isSecondOfTripletPair(voice, bIndex, value)) {
			// second time
			bStart = ((bStart - bDuration) + (tripletTime * 2));
			bDuration = tripletTime;
		}
		return new BeatTicks(bStart, bDuration);
	}

	// no next note in the voice, or it starts after a gap, or it has the same duration
	private static boolean isFirstOfTripletPair(TGVoice voice, int bIndex, int value) {
		TGVoice next = nextBeat(voice, bIndex);
		return (next == null || next.getBeat().getStart() > (voice.getBeat().getStart() + voice.getDuration().getTime()) || next.getDuration().isEqual(newDuration(value)));
	}

	// no previous note in the voice, or it starts more than one such duration earlier, or it has the same duration
	private static boolean isSecondOfTripletPair(TGVoice voice, int bIndex, int value) {
		TGVoice previous = previousBeat(voice, bIndex);
		return (previous == null || previous.getBeat().getStart() < (voice.getBeat().getStart() - voice.getDuration().getTime()) || previous.getDuration().isEqual(newDuration(value)));
	}

	private static TGDuration newTripletDuration(int value) {
		TGDuration duration = newDuration(value);
		duration.getDivision().setEnters(3);
		duration.getDivision().setTimes(2);
		return duration;
	}

	private static TGDuration newDuration(int value) {
		TGDuration duration = FACTORY.newDuration();
		duration.setValue(value);
		return duration;
	}

	// the voice of the latest beat before this one in the measure that is not empty; none when there is none
	private static TGVoice previousBeat(TGVoice beat, int bIndex) {
		TGVoice previous = null;
		for (int b = bIndex - 1; b >= 0; b--) {
			TGBeat current = beat.getBeat().getMeasure().getBeat( b );
			if(current.getStart() < beat.getBeat().getStart() && !current.getVoice(beat.getIndex()).isEmpty()){
				if(previous == null || current.getStart() > previous.getBeat().getStart()){
					previous = current.getVoice(beat.getIndex());
				}
			}
		}
		return previous;
	}

	// the voice of the earliest beat after this one in the measure that is not empty; none when there is none
	private static TGVoice nextBeat(TGVoice beat, int bIndex) {
		TGVoice next = null;
		for (int b = bIndex + 1; b < beat.getBeat().getMeasure().countBeats(); b++) {
			TGBeat current = beat.getBeat().getMeasure().getBeat( b );
			if(current.getStart() > beat.getBeat().getStart() && !current.getVoice(beat.getIndex()).isEmpty()){
				if(next == null || current.getStart() < next.getBeat().getStart()){
					next = current.getVoice(beat.getIndex());
				}
			}
		}
		return next;
	}

	// the delay in ticks of each string (string 1 first) in the beat's stroke, of a track with so many strings: a down
	// stroke strikes the strings of its notes that are not tied from the lowest up, an up stroke from the highest down,
	// each one its increment after the one before; a beat without stroke delays none
	public static int[] strokes(TGBeat beat, int stringCount) {
		int[] stroke = new int[stringCount];
		int direction = beat.getStroke().getDirection();
		if (direction != TGStroke.STROKE_NONE) {
			int stringsUsed = stringsStruck(beat);
			int strokeMove = 0;
			int strokeIncrement = beat.getStroke().getIncrementTime(beat);
			for (int i = 0; i < stroke.length; i++) {
				int index = (direction == TGStroke.STROKE_DOWN ? (stroke.length - 1) - i : i);
				if ((stringsUsed & (0x01 << index)) != 0) {
					stroke[index] = strokeMove;
					strokeMove += strokeIncrement;
				}
			}
		}
		return stroke;
	}

	// the strings of the notes of the beat that are not tied, one bit each, string 1 the lowest bit
	private static int stringsStruck(TGBeat beat) {
		int stringsUsed = 0;
		for (int vIndex = 0; vIndex < beat.countVoices(); vIndex++) {
			TGVoice voice = beat.getVoice(vIndex);
			for (int nIndex = 0; nIndex < voice.countNotes(); nIndex++) {
				TGNote note = voice.getNote(nIndex);
				if (!note.isTiedNote()) {
					stringsUsed |= 0x01 << (note.getString() - 1);
				}
			}
		}
		return stringsUsed;
	}

	// where the note starts, its beat starting there, delayed by its string's place in the stroke
	public static long strokeStart(TGNote note, long start, int[] strokes) {
		return (start + strokes[note.getString() - 1]);
	}

	// how long the note sounds, sounding that long unstroked: its string's delay in the stroke taken off, when it is
	// longer than that
	public static long strokeDuration(TGNote note, long duration, int[] strokes) {
		return (duration > strokes[note.getString() - 1] ? (duration - strokes[note.getString() - 1]) : duration);
	}

	// how long a staccato note sounds
	public static long staccato(long duration) {
		return (long) (duration * STACCATO_PERCENT / 100.00);
	}

	// how long the (not tied) note sounds, from its duration: through the tied notes on its string that follow it, and,
	// letting ring, through the beats after it, over the measures as played from the one it is in (mIndex), its beat the
	// bIndex-th
	public static long sounding(TGTrack track, TGNote note, PlayedMeasures measures, int mIndex, int bIndex, long duration) {
		long lastEnd = (note.getVoice().getBeat().getStart() + note.getVoice().getDuration().getTime() + measures.moveOf(mIndex));
		SoundingNote sounding = new SoundingNote(note, mIndex, duration, lastEnd);
		int nextBIndex = (bIndex + 1);
		for (int m = mIndex; m < measures.count(); m++) {
			TGMeasure measure = track.getMeasure(measures.indexOf(m));
			for (int b = nextBIndex; b < measure.countBeats(); b++) {
				TGBeat beat = measure.getBeat(b);
				TGVoice voice = beat.getVoice(note.getVoice().getIndex());
				if (!voice.isEmpty() && sounding.endsAt(measures.moveOf(m), m, beat, voice)) {
					return sounding.duration;
				}
			}
			nextBIndex = 0;
		}
		return sounding.duration;
	}

	// a note while it sounds: how long it lasts so far, through the tied notes and (letting ring) the beats after it
	private static class SoundingNote {
		private final TGNote note;
		private final int mIndex;
		private boolean letRing;
		private boolean letRingBeatChanged;
		private long lastEnd;
		private long duration;

		public SoundingNote(TGNote note, int mIndex, long duration, long lastEnd) {
			this.note = note;
			this.mIndex = mIndex;
			this.duration = duration;
			this.lastEnd = lastEnd;
			this.letRing = note.getEffect().isLetRing();
			this.letRingBeatChanged = false;
		}

		// goes on through a voice that is not empty, in the m-th measure played (moved by move): whether the note stops
		// sounding there
		public boolean endsAt(long move, int m, TGBeat beat, TGVoice voice) {
			if(voice.isRestVoice()){
				return true;
			}
			int noteCount = voice.countNotes();
			for (int n = 0; n < noteCount; n++) {
				TGNote nextNote = voice.getNote( n );
				if ((!nextNote.equals(this.note) || this.mIndex != m) && this.endsWith(nextNote, move, beat, m, voice)) {
					return true;
				}
			}
			this.ringThrough(voice);
			return false;
		}

		private void ringThrough(TGVoice voice) {
			if(this.letRing && !this.letRingBeatChanged){
				this.duration += ( voice.getDuration().getTime() );
				this.lastEnd += voice.getDuration().getTime();
			}
			this.letRingBeatChanged = false;
		}

		// whether a following note ends this one; a tied note on its string lengthens it instead
		private boolean endsWith(TGNote nextNote, long move, TGBeat beat, int m, TGVoice voice) {
			if (this.letRing && this.letRingEndsAt(nextNote, m, voice)) {
				return true;
			}
			if (nextNote.getString() != this.note.getString()) {
				return false;
			}
			if (!nextNote.isTiedNote()) {
				return true;
			}
			this.duration += (move + beat.getStart() - this.lastEnd) + (nextNote.getVoice().getDuration().getTime());
			this.lastEnd = (move + beat.getStart() + voice.getDuration().getTime());
			this.letRing = (nextNote.getEffect().isLetRing());
			this.letRingBeatChanged = true;
			return false;
		}

		// letting ring ends at a repeat close, or, sounding through this voice, at a note that does not let ring
		private boolean letRingEndsAt(TGNote nextNote, int m, TGVoice voice) {
			if ((this.mIndex != m) && (this.note.getVoice().getBeat().getMeasure().getRepeatClose() > 0)) {
				return true;
			}
			if (!nextNote.getEffect().isLetRing()) {
				this.duration += voice.getDuration().getTime();
				return true;
			}
			return false;
		}
	}
}
