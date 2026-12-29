package app.tuxguitar.audio;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiSongTicks;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * What an app shows while it records, a recording or a practice session that records: that it does, how long the song
 * has played since it started (a Count In is no part of it), the armed tracks, and a warning while an input has
 * delivered no sound (nothing above SOUND) by GRACE_MILLIS after the first note I was to play (TGFirstNote). The warning
 * stops nothing, goes once the input is heard, and does not come back in that recording: a rest is no fault. An app
 * reads it several times a second, always on the same thread. One per context.
 */
public final class TGRecordingLight {

	// how long after a note is due an input may stay silent
	static final long GRACE_MILLIS = 3000;
	// what is louder is sound: a 256th of full scale, about -48 dBFS; a cable's hum or an input's hiss is quieter
	static final double SOUND = TGMeterScale.decibels(1 / 256f);
	// where the song plays when it does not
	static final long NOWHERE = -1;

	private static final String NO_SOUND = "audio.recording.no-sound";
	// a time not reached
	private static final long NEVER = Long.MAX_VALUE;

	private final TGContext context;
	// the song's tick playing now, else NOWHERE
	private final LongSupplier playhead;
	// now, in milliseconds
	private final LongSupplier clock;
	// the track I follow; an app that has none to say follows none
	private Supplier<TGTrack> followed = () -> null;
	// what is recorded now; null when nothing is
	private Lit lit;

	TGRecordingLight(TGContext context, LongSupplier playhead, LongSupplier clock) {
		this.context = context;
		this.playhead = playhead;
		this.clock = clock;
	}

	public static TGRecordingLight getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGRecordingLight.class.getName(),
			key -> new TGRecordingLight(key, () -> playhead(key), () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime())));
	}

	// the player's; its sequencer does not run during a recording's Count In
	static long playhead(TGContext context) {
		MidiPlayer player = MidiPlayer.getInstance(context);
		try {
			return (player.getSequencer().isRunning() ? MidiSongTicks.getStart(player, TGDocumentManager.getInstance(context).getSong(), player.getTickPosition()) : NOWHERE);
		} catch (MidiPlayerException e) {
			throw new IllegalStateException(e);
		}
	}

	// the track whose tab I follow as a recording starts (the caret's)
	public void setFollowed(Supplier<TGTrack> followed) {
		this.followed = followed;
	}

	// as it is now; none when nothing records
	public Optional<TGRecordingNow> read() {
		TGAudioSession session = TGAudioSession.getInstance(this.context);
		if (!session.isRecording() && !session.isPracticeRecording()) {
			this.lit = null;
			return Optional.empty();
		}
		if (this.lit == null) {
			TGDocumentManager document = TGDocumentManager.getInstance(this.context);
			this.lit = new Lit(new TGFirstNote(document.getSongManager(), document.getSong(), this.followed.get()));
		}
		return Optional.of(this.lit.read(session, this.clock.getAsLong()));
	}

	/** One recording, from the first time it is read. */
	private final class Lit {

		private final TGFirstNote note;
		private final Set<TGTrack> heard = new HashSet<TGTrack>();
		private long tick = NOWHERE;
		// when the song started playing, and when its first note was due
		private long started = NEVER;
		private long due = NEVER;

		Lit(TGFirstNote note) {
			this.note = note;
		}

		TGRecordingNow read(TGAudioSession session, long now) {
			this.follow(TGRecordingLight.this.playhead.getAsLong(), now);
			List<TGTrack> armed = session.getArmedTracks(TGDocumentManager.getInstance(TGRecordingLight.this.context).getSong());
			armed.stream().filter(track -> session.getInputLevel(track).getLevel() > SOUND).forEach(this.heard::add);
			return new TGRecordingNow(time(now - Math.min(now, this.started)), armed, this.warning(armed, now));
		}

		// the song plays once it moves on: it waits on a turn's first tick through the turn's break and Count In
		private void follow(long tick, long now) {
			if (this.tick != NOWHERE && tick != NOWHERE && tick != this.tick) {
				this.started = Math.min(this.started, now);
				this.due = (this.note.isDue(tick) ? Math.min(this.due, now) : this.due);
			}
			this.tick = tick;
		}

		private String warning(List<TGTrack> armed, long now) {
			List<TGTrack> silent = (now - Math.min(now, this.due) >= GRACE_MILLIS ? armed.stream().filter(track -> !this.heard.contains(track)).collect(Collectors.toList()) : Collections.<TGTrack>emptyList());
			String inputs = silent.stream().flatMap(TGRecordingLight.this::inputs).distinct().sorted().map(String::valueOf).collect(Collectors.joining(", "));
			return (inputs.isEmpty() ? "" : TGMessagesManager.getProperty(NO_SOUND, new Object[] {inputs}));
		}
	}

	// the input channels the track records from
	private Stream<Integer> inputs(TGTrack track) {
		TGDocumentManager document = TGDocumentManager.getInstance(this.context);
		TGAudioInput input = document.getSongManager().getChannel(document.getSong(), track.getChannelId()).getAudioInput();
		return IntStream.range(0, input.countChannels()).mapToObj(input::getChannel);
	}

	// minutes and seconds
	private static String time(long millis) {
		long seconds = TimeUnit.MILLISECONDS.toSeconds(millis);
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}
}
