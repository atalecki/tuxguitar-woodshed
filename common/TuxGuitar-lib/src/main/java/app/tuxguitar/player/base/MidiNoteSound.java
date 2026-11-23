package app.tuxguitar.player.base;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;

/**
 * How TuxGuitar sounds a note of the tab: the key of a fret, the key a harmonic sounds, whether a grace note goes on
 * the beat, how long a note sounds through its tied notes and letting ring, and staccato. MidiSequenceParser plays notes
 * by these rules; whoever must know what the player plays (scoring a take against the tab) asks them here.
 */
public final class MidiNoteSound {

	// staccato sounds this share of the note, in percent
	private static final double STACCATO_PERCENT = 50.00;

	private MidiNoteSound() {
	}

	/** The measures as a sequence plays them, in order: the index of each in the track, and how far it is moved. */
	public interface PlayedMeasures {
		int count();

		int indexOf(int played);

		long moveOf(int played);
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
