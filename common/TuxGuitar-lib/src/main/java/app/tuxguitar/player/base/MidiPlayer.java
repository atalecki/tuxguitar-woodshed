package app.tuxguitar.player.base;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.event.TGEventManager;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSteps;
import app.tuxguitar.practice.TGPracticeTurn;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.practice.TGTempoScale;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGChannelParameter;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTempo;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadLoop;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGLock;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

public class MidiPlayer{

	private static final TGLog LOG = TGLog.get(MidiPlayer.class);

	public static final int MAX_VOLUME = 10;
	private static final long TIMER_DELAY = 10;

	private TGContext context;
	private MidiSequencer sequencer;
	private MidiSynthesizerProxy synthesizerProxy;
	private MidiChannelRouter channelRouter;
	private MidiTransmitter outputTransmitter;
	private MidiOutputPort outputPort;
	private MidiPlayerMode mode;
	private MidiPlayerCountDown countDown;
	private String sequencerKey;
	private String outputPortKey;
	private List<MidiOutputPortProvider> outputPortProviders;
	private List<MidiSequencerProvider> sequencerProviders;
	private int volume;
	private boolean running;
	private boolean paused;
	private boolean changeTickPosition;
	private boolean metronomeEnabled;
	private MidiClick click = MidiClick.DEFAULT;
	// the folder of the user's own click sounds (see MidiClickSound.own); null until given
	private String clickSoundsFolder;
	private int metronomeTrack;
	private int infoTrack;
	private int loopSHeader;
	private int loopEHeader;
	private TGBeat selectionStartBeat;
	private TGBeat selectionEndBeat;
	private boolean isNewSelection;
	private long startTick = TGDuration.QUARTER_TIME;
	private Long selectionStartTick = null;
	private long loopSPosition;
	private boolean anySolo;
	protected long tickLength;
	protected long tickPosition;
	private boolean tryOpenFistDevice;
	private TreeMap<Long, TGTempo> tempoMap;	// ordered map of ticks where tempo changes
	private TreeMap<Long, Long> timestampMap;	// ordered map of timestamps (ms) where tempo changes, not considering tempo defined by player mode
	// the passes the sequencer started again by itself that the player has seen (see followLoop), and the next pass
	// given to it, parsed at the percent the mode plays it at, until it starts
	private int passes;
	private MidiSequenceParser nextPass;
	// the interleaved practice session playing (null: the song plays); volatile, read without the lock (getPracticeTurns)
	private volatile MidiPractice practice;
	protected TGLock lock;

	private MidiPlayer(TGContext context) {
		this.context = context;
		this.lock = new TGLock(context);
		this.volume = MAX_VOLUME;
		this.outputPortProviders = new ArrayList<MidiOutputPortProvider>();
		this.sequencerProviders = new ArrayList<MidiSequencerProvider>();
		this.tryOpenFistDevice = false;
		this.tempoMap = new TreeMap<Long, TGTempo>();
		this.timestampMap = new TreeMap<Long, Long>();
		this.reset();
	}

	public void lock() {
		this.lock.lock();
	}

	public void unlock() {
		this.lock.unlock();
	}

	// runs the action while holding the player's lock
	private void runLocked(Runnable action) {
		this.readLocked(() -> {
			action.run();
			return null;
		});
	}

	// reads the value while holding the player's lock
	private <T> T readLocked(Supplier<T> value) {
		try {
			this.lock();

			return value.get();
		} finally {
			this.unlock();
		}
	}

	public void reset(){
		try {
			this.lock();

			this.stop();
			this.tickPosition = this.startTick;
			this.setChangeTickPosition(false);
		} finally {
			this.unlock();
		}
	}

	public void close(){
		try {
			this.lock();

			this.closeSequencer();
			this.closeOutputPort();
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void stopSequencer() {
		try {
			this.lock();

			if( this.getSequencer().isRunning() ){
				this.getSequencer().stop();
			}
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void stop(boolean paused) {
		try {
			this.lock();

			this.setPaused(paused);
			this.stopSequencer();
			this.setRunning(false);
			this.endPracticeUnless(paused);
		} finally {
			this.unlock();
		}
	}

	public void stop() {
		this.runLocked(() -> this.stop(false));
	}

	public void pause(){
		this.runLocked(() -> this.stop(true));
	}

	// plays the session from its first turn, its turns chosen from the seed (see MidiPractice), each its own Count In as
	// long as the player's Count In, which need not be on, at the session's own tempo, whatever the mode's Percentage of
	// Tempo (see practise(TGPracticeCourse))
	public void practise(TGPracticeSession session, long seed) throws MidiPlayerException, TGPracticeRefusal {
		this.practise(session.course(seed, this.getCountDown()::clicks));
	}

	// plays the course from its first turn, each turn at its own tempo scale (see MidiPractice); Play looped and the
	// selection take no part. Stop, moving the position and the course ending end it; Pause keeps it, and Play then
	// plays the paused turn again from its Count In. A sequencer that cannot take the turns added while it plays refuses
	// it, before anything changes
	public void practise(TGPracticeCourse course) throws MidiPlayerException, TGPracticeRefusal {
		MidiSequencer sequencer = this.getSequencer();
		if( !sequencer.takesEventsWhilePlaying() ){
			throw new TGPracticeRefusal("transport.practice.refusal.sequencer", course.getModeName(), sequencer.getName());
		}
		this.runLocked(() -> {
			this.stop();
			this.practice = new MidiPractice(course, this.getSong(), TGPracticeJournal.getInstance(this.context).sink(this.getSong()), plan -> this.overdue(course, plan));
			TGPracticeUnderWay.getInstance(this.context).begin(course);
		});
		this.play();
	}

	// whether the session held has steps to go back over (Repeat step, Previous step): interleaved click-up's, playing
	// or paused
	public boolean hasSteps() {
		return this.readLocked(() -> this.isPractising() && this.practice.getCourse().getSteps().isPresent());
	}

	// Repeat step: the step under way plays again at once from its Count In (paused: Play plays it so), then the steps
	// after it; without steps to go back over, nothing changes
	public void repeatStep() throws MidiPlayerException {
		this.goBack(TGPracticeSteps::repeat);
	}

	// Previous step: the step before the one under way (during the first, the first) plays at once from its Count In
	// (paused: Play plays it so), then the steps after it; without steps to go back over, nothing changes
	public void previousStep() throws MidiPlayerException {
		this.goBack(TGPracticeSteps::previous);
	}

	// the step the course's steps choose during the turn under way takes its place (see MidiPractice.replay); playing,
	// the sequencer starts again on it at once
	private void goBack(ToIntBiFunction<TGPracticeSteps, Integer> choice) throws MidiPlayerException {
		try {
			this.lock();

			if( this.isPractising() && this.practice.replay(this.tickPosition, choice) ){
				this.setChangeTickPosition(true);
				this.relay();
			}
		} finally {
			this.unlock();
		}
	}

	// whether a session is held, playing or paused (one that ended is not)
	public boolean isPractising() {
		return this.readLocked(() -> this.practice != null && !this.practice.getCourse().isEnded());
	}

	// whether Stop has anything to stop: the player running, or a session held
	public boolean isRunningOrPractising() {
		return this.isRunning() || this.isPractising();
	}

	// the turn of the session held, as the app shows it (turn 3 of 12, line 5); none without one
	public Optional<TGPracticeTurn> getPracticeTurn() {
		return this.readLocked(() -> (this.isPractising() ? Optional.of(this.practice.turn(this.tickPosition)) : Optional.empty()));
	}

	// the break the session's player counts down now, as the app shows it (the break before turn 2, 0:12 left); none
	// while a turn plays, while paused, or without a session
	public Optional<TGPracticeTurn> getRest() {
		return this.readLocked(() -> (this.isRunning() ? this.getPracticeTurn().filter(TGPracticeTurn::isBreak) : Optional.<TGPracticeTurn>empty()));
	}

	// the tempo scale the song is heard at now, as the app shows the tempo: in a session, the scale of the turn the
	// player is in (a click-up step's); else the Percentage of Tempo in effect
	public TGTempoScale getHeardScale() {
		return this.readLocked(() -> (this.isPractising() ? this.practice.scaleAt(this.tickPosition) : TGTempoScale.percent(this.getMode().getCurrentPercent())));
	}

	// the turns of the session playing that its sequence holds, from its first (see MidiPractice); none without one.
	// Read without the player's lock (the audio thread reads it each block)
	public List<MidiPracticeTurn> getPracticeTurns() {
		MidiPractice playing = this.practice;
		return (playing != null ? playing.getLaid() : Collections.<MidiPracticeTurn>emptyList());
	}

	// a turn of the course still undecided long after its end sounded counts as made: the app shows its last score as not
	// scored
	private void overdue(TGPracticeCourse course, TGPracticePlan plan) {
		LOG.warn("a pass of interleaved click-up was not scored in time: it counts as made");
		TGPracticeUnderWay.getInstance(this.context).setLastScore(course, TGPassScore.notScored(plan));
	}

	// a pause keeps the session
	private void endPracticeUnless(boolean paused) {
		if( !paused ){
			this.endPractice();
		}
	}

	// a session that ended while paused (an edit ends it) is left: the song plays from where the player paused
	private void leaveEndedPractice() {
		if( this.practice != null && this.practice.getCourse().isEnded() ){
			this.tickPosition = this.practice.songTick(this.tickPosition);
			this.practice = null;
		}
	}

	// the session playing ends (it stays ended); the song plays from now on
	private void endPractice() {
		if( this.practice != null ){
			this.practice.getCourse().end();
			this.practice = null;
		}
	}

	public synchronized void play() throws MidiPlayerException{
		try {
			this.lock();

			final boolean notifyStarted = (!this.isRunning());
			this.setRunning(true);
			this.stopSequencer();
			this.checkDevices();
			this.updateLoop(true);
			this.leaveEndedPractice();
			this.addSequence();
			this.updateTracks();
			this.updateChannels();
			this.setMetronomeEnabled(isMetronomeEnabled());
			this.getCountDown().setTempoPercent(getMode().getCurrentPercent());
			this.changeTickPosition();
			if (this.selectionStartBeat==null || this.selectionEndBeat==null) {
				// nothing selected
				this.selectionStartTick = null;
				this.startTick = this.tickPosition;
			} else {
				if (this.selectionStartTick == null) {
					this.selectionStartTick = this.tickPosition;
					this.startTick = this.tickPosition;
				}
			}

			TGThreadManager.getInstance(this.context).start(new Runnable() {
				public void run() {
					runPlayStartWhenReady(notifyStarted);
				}
			});
		}catch (Throwable throwable) {
			this.reset();
			throw new MidiPlayerException(throwable.getMessage(),throwable);
		}finally{
			this.unlock();
		}
	}

	public void runPlayStartWhenReady(final boolean notifyStarted) {
		TGThreadManager.getInstance(this.context).loop(new TGThreadLoop() {
			public Long process() {
				return (runPlayStartWhenReadyProcess(notifyStarted) ? BREAK : 0l);
			}
		});
	}

	public boolean runPlayStartWhenReadyProcess(boolean notifyStarted) {
		try {
			if(!this.getSynthesizerProxy().isBusy()) {
				this.runPlayStartProcess(notifyStarted);

				return true;
			}
		} catch (Throwable throwable) {
			this.reset();

			throwable.printStackTrace();
		}
		return false;
	}

	public void runPlayStartProcess(boolean notifyStarted) {
		try {
			// Start
			if( notifyStarted ){
				this.notifyStarted();
			}

			this.playCountDown();
			this.startSequencer();

			// Play loop
			runPlayLoop();
		}catch (Throwable throwable) {
			this.reset();

			throwable.printStackTrace();
		}
	}

	// a session's turns each have their Count In in the sequence
	private void playCountDown() {
		if( this.getCountDown().isEnabled() && this.practice == null ){
			this.notifyCountDownStarted();
			this.getCountDown().start();
			this.notifyCountDownStopped();
		}
	}

	// a running player starts its sequencer, from the new position if one was set, on the sample clock of the
	// synthesizer when it has one; then reads where it is
	private void startSequencer() throws MidiPlayerException {
		try {
			this.lock();
			if( this.isRunning() ){
				if( this.isChangeTickPosition() ){
					this.changeTickPosition();
				}
				this.getSequencer().setClock(this.getSampleClock());
				this.getSequencer().start();
				this.passes = this.getSequencer().getPasses();
				this.nextPass = null;
				this.followLoop();
			}

			this.tickLength = getSequencer().getTickLength();
			this.tickPosition = getSequencer().getTickPosition();
		} finally {
			this.unlock();
		}
	}

	public void runPlayLoop() {
		TGThreadManager.getInstance(this.context).loop(new TGThreadLoop() {
			public Long process() {
				return (runPlayLoopProcess() ? TIMER_DELAY : BREAK);
			}
		});
	}

	public boolean runPlayLoopProcess() {
		try {
			// Play loop
			if( this.getSequencer().isRunning() && this.isRunning()) {
				boolean loopsItself;
				try {
					this.lock();

					if( this.isChangeTickPosition()) {
						this.changeTickPosition();
					}
					this.tickPosition = getSequencer().getTickPosition();
					loopsItself = this.followLoop();
					this.followPractice();
				} finally {
					this.unlock();
				}
				return loopsItself || !this.loopsAtTheScheduledEnd();
			}

			else {
				runPlayEndProcess();
			}
		}catch (Throwable throwable) {
			this.reset();

			throwable.printStackTrace();
		}
		return false;
	}

	// tells the sequencer where the song plays again once it ends (Play looped on, no selection), or that it ends there:
	// true when the sequencer starts each pass itself, on the frame the last one ends on (on a sample clock). Each pass it
	// started since is one loop; the pass after the one playing is given as the mode will play it
	private boolean followLoop() throws MidiPlayerException {
		boolean loops = this.loopsAtTheEnd();
		boolean itself = this.getSequencer().loop(loops ? this.getLoopSPosition() : -1);
		this.passesStarted();
		if( itself && loops && this.nextPass == null ){
			this.nextPass = this.parse(this.getSequencer().createNextPass(this.sequenceTracks()), this.nextPercent());
		}
		return itself;
	}

	// a session that ended stops the player (an edit ends it); else the practice history is told the measures that
	// have sounded (its journal's sink for the song, as the session started), and its next turn is added once the one
	// before has started; a session over (its course decided no turn follows, the last one sounded) finishes as at its
	// sequence's end
	private void followPractice() throws MidiPlayerException {
		if( this.practice != null && this.practice.getCourse().isEnded() ){
			this.stop();
		} else if( this.practice != null ){
			this.practice.sounded(this.tickPosition);
			this.followPractice(this.practice);
		}
	}

	private void followPractice(MidiPractice playing) throws MidiPlayerException {
		if( playing.isOver(this.tickPosition) ){
			this.finish();
		} else {
			playing.follow(this.getSequencer().getScheduledTickPosition());
		}
	}

	// the tracks of the sequence the song plays as: the song's, then the info track and the Metronome's (the last)
	private int sequenceTracks() {
		return this.getSong().countTracks() + 2;
	}

	// each pass the sequencer started by itself since the last look: the mode's next loop, notified
	private void passesStarted() throws MidiPlayerException {
		for( ; this.passes < this.getSequencer().getPasses(); this.passes++ ){
			this.getMode().notifyLoop();
			this.nextPassPlays();
			this.notifyLoop();
		}
	}

	// the next pass given plays: its tempos are the player's (none given: the pass played again keeps them)
	private void nextPassPlays() {
		if( this.nextPass != null ){
			this.tempoMap = this.nextPass.getTempoMap();
			this.timestampMap = this.nextPass.getTimestampMap();
		}
		this.nextPass = null;
	}

	// the percent of the tempo the mode plays its next pass at
	private int nextPercent() {
		MidiPlayerMode next = new MidiPlayerMode();
		next.copyFrom(this.getMode());
		next.notifyLoop();
		return next.getCurrentPercent();
	}

	// the next pass of a loop starts where this one is scheduled to end, while the output still sounds its end
	private boolean loopsAtTheScheduledEnd() throws MidiPlayerException {
		if( this.loopsAtTheEnd() && getSequencer().getScheduledTickPosition() >= this.tickLength ){
			this.finish();
			return true;
		}
		return false;
	}

	private boolean loopsAtTheEnd() {
		return this.getMode().isLoop() && (this.selectionEndBeat==null) && this.practice == null;
	}

	public void runPlayEndProcess() {
		try {
			// Finish
			try {
				this.lock();
				if( this.isRunning()){
					if( this.tickPosition >= (this.tickLength - (TGDuration.QUARTER_TIME / 2) )){
						this.finish();
					} else {
						this.stop(isPaused());
					}
				}

				if(!this.isRunning() ){
					this.notifyStopped();
				}
			} finally {
				this.unlock();
			}
		}catch (Throwable throwable) {
			this.reset();

			throwable.printStackTrace();
		}
	}

	private void finish() throws MidiPlayerException{
		try {
			this.lock();

			if( this.loopsAtTheEnd() ){
				this.stopSequencer();
				this.setTickPosition(TGDuration.QUARTER_TIME);
				this.getMode().notifyLoop();
				this.notifyLoop();
				this.play();

				return;
			}
			this.soundedToTheEnd();
			this.reset();
		} finally {
			this.unlock();
		}
	}

	// a session whose sequence has played to its end (the play loop last looked a moment before it): the measures up to
	// there have sounded
	private void soundedToTheEnd() {
		if( this.practice != null ){
			this.practice.soundedToTheEnd();
		}
	}

	public void updateLoop( boolean force ){
		try {
			this.lock();

			if( force || !this.isRunning() ){
				int hCount = this.getSong().countMeasureHeaders();
				this.loopSHeader = -1;
				this.loopEHeader = -1;
				if( this.hasSelection() ){
					this.loopSHeader = this.selectionStartBeat.getMeasure().getNumber();
					this.loopEHeader = this.selectionEndBeat.getMeasure().getNumber();
				} else if( getMode().isLoop() ){
					this.loopSHeader = existingHeader(getMode().getLoopSHeader(), hCount);
					this.loopEHeader = existingHeader(getMode().getLoopEHeader(), hCount);
				}
				this.loopSPosition = this.findLoopStartPosition(hCount);
			}
		} finally {
			this.unlock();
		}
	}

	private boolean hasSelection() {
		return (this.selectionStartBeat != null && this.selectionEndBeat != null);
	}

	// the header number, or -1 when it is beyond the song's headers
	private static int existingHeader(int header, int hCount) {
		return (header <= hCount ? header : -1);
	}

	// the start of the loop's first header, or the song start when the loop has none
	private long findLoopStartPosition(int hCount) {
		if( this.loopSHeader > 0 && this.loopSHeader <= hCount ){
			TGMeasureHeader header = this.getSongManager().getMeasureHeader( getSong(), this.loopSHeader );
			if( header != null ){
				return header.getStart();
			}
		}
		return TGDuration.QUARTER_TIME;
	}

	// the song into the sequence, at the percent of its tempo, over the selection, else the loop
	private MidiSequenceParser parse(MidiSequenceHandler sequence, int percent) {
		MidiSequenceParser midiSequenceParser = this.parser();
		midiSequenceParser.setTempoPercent(percent);
		if (this.selectionEndBeat!=null) {
			midiSequenceParser.setSHeader( selectionStartBeat.getMeasure().getNumber() );
			midiSequenceParser.setEHeader( selectionEndBeat.getMeasure().getNumber() );
		} else {
			midiSequenceParser.setSHeader( getLoopSHeader() );
			midiSequenceParser.setEHeader( getLoopEHeader() );
		}
		midiSequenceParser.parse(sequence);
		return midiSequenceParser;
	}

	// a parser of the song as the player plays it
	private MidiSequenceParser parser() {
		MidiSequenceParser midiSequenceParser = new MidiSequenceParser(this.getSong(), this.getSongManager(), MidiSequenceParser.DEFAULT_PLAY_FLAGS);
		midiSequenceParser.setMetronomeChannelId(this.getClickChannels().clicks());
		midiSequenceParser.setMetronomeClick(getClick());
		return midiSequenceParser;
	}

	public void checkDevices() throws Throwable {
		try {
			this.lock();

			this.getSequencer().check();
			if( this.getOutputPort() != null ){
				this.getOutputPort().check();
			}
		} finally {
			this.unlock();
		}
	}

	public int getVolume() {
		return this.readLocked(() -> this.volume);
	}

	public void setVolume(int volume) {
		try {
			this.lock();

			this.volume = volume;
			if (this.isRunning()) {
				this.updateChannels();
			}
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void setRunning(boolean running) {
		this.runLocked(() -> this.running = running);
	}

	public boolean isRunning() {
		try {
			this.lock();

			return (this.running || this.getSequencer().isRunning());
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
		return false;
	}

	private boolean isPaused() {
		return this.readLocked(() -> this.paused);
	}

	private void setPaused(boolean paused) {
		this.runLocked(() -> this.paused = paused);
	}

	protected boolean isChangeTickPosition() {
		return this.readLocked(() -> this.changeTickPosition);
	}

	private void setChangeTickPosition(boolean changeTickPosition) {
		this.runLocked(() -> this.changeTickPosition = changeTickPosition);
	}

	// moving the position during a session ends it: the song plays on from there
	public void setTickPosition(long position) {
		try {
			this.lock();

			this.tickPosition = position;
			this.setChangeTickPosition(true);
			if( this.practice != null ){
				this.leavePractice();
			}
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	// the session ends; playing, the sequencer starts again on the song's sequence, from the new position
	private void leavePractice() throws MidiPlayerException {
		this.endPractice();
		this.relay();
	}

	// playing, the sequencer starts again on a new sequence (the song's, or the session's from the turn under way), from
	// the new position
	private void relay() throws MidiPlayerException {
		if( this.isRunning() ){
			this.stopSequencer();
			this.updateLoop(true);
			this.addSequence();
			this.updateTracks();
			this.setMetronomeEnabled(isMetronomeEnabled());
			this.startSequencer();
		}
	}

	// in a session, the song's tick the sequence plays (see MidiPractice.songTick)
	public long getTickPosition() {
		return this.readLocked(() -> (this.practice != null ? this.practice.songTick(this.tickPosition) : this.tickPosition));
	}

	public TGTempo getCurrentTempo() {
		try {
			this.lock();
			Map.Entry<Long, TGTempo> lastTempo = this.tempoMap.floorEntry(this.tickPosition);

			return lastTempo == null ? null : lastTempo.getValue();
		} finally {
			this.unlock();
		}
	}

	// does not consider tempo alteration defined in player mode
	public Long getCurrentTimestamp() {
		try {
			this.lock();
			Map.Entry<Long, TGTempo> lastTempo = this.tempoMap.floorEntry(this.tickPosition);
			Map.Entry<Long, Long> lastTimestamp = this.timestampMap.floorEntry(this.tickPosition);
			if (lastTimestamp == null) {
				return null;
			}
			long t = lastTimestamp.getValue();
			return t + lastTempo.getValue().getTicksInMillis(this.tickPosition - lastTempo.getKey());
		} finally {
			this.unlock();
		}
	}


	protected void changeTickPosition(){
		try {
			this.lock();
			if( this.isRunning()){
				this.tickPosition = this.findPlayPosition();
				this.getSequencer().setTickPosition(this.tickPosition);
			}
			setChangeTickPosition(false);
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	// the first measure of a selection made since the last move (once), else the position, but not before the loop start
	private long findPlayPosition() {
		if( this.practice != null ){
			return this.practice.getStart();
		}
		if( this.isNewSelection && this.hasSelection() ){
			this.isNewSelection = false;
			return this.selectionStartBeat.getMeasure().getStart();
		}
		return Math.max(this.tickPosition, this.getLoopSPosition());
	}

	public void addSequence() {
		try{
			this.lock();

			MidiSequenceParser midiSequenceParser = (this.practice != null ? this.startPractice() : this.parse(getSequencer().createSequence(this.sequenceTracks()), getMode().getCurrentPercent()));
			this.tempoMap = midiSequenceParser.getTempoMap();
			this.timestampMap = midiSequenceParser.getTimestampMap();
			this.infoTrack = midiSequenceParser.getInfoTrack();
			this.metronomeTrack = midiSequenceParser.getMetronomeTrack();
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	// the session's first turn (after a pause, the paused one) into a new sequence, each turn at its own tempo scale: the
	// parser of its turns
	private MidiSequenceParser startPractice() throws MidiPlayerException {
		MidiSequenceHandler sequence = getSequencer().createSequence(this.sequenceTracks());
		MidiSequenceParser parser = this.parser();
		this.practice.play(this.tickPosition, TGDuration.QUARTER_TIME, new MidiPractice.Sequence() {
			public void lay(MidiPracticeTurn turn, boolean setup) {
				parser.parseTurn(sequence, turn, setup);
			}

			public void holdAfter(MidiPracticeTurn pass, long tick) {
				parser.parseHold(sequence, pass, tick);
			}

			public void holdTo(long tick) {
				sequence.holdTo(tick);
			}
		});
		return parser;
	}

	public void resetChannels() {
		try {
			this.lock();

			this.closeChannels();
			this.updateChannels();
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void closeChannels() throws MidiPlayerException{
		try {
			this.lock();

			// Remove all channels.
			Iterator<Integer> iterator = getChannelRouter().getMidiChannelIds().iterator();
			while( iterator.hasNext() ){
				int channelId = iterator.next().intValue();

				this.getSynthesizerProxy().closeChannel(getChannelRouter().getMidiChannel(channelId));
				this.getChannelRouter().removeMidiChannel(channelId);
			}
		} finally {
			this.unlock();
		}
	}

	// the channels the clicks go to, for this synthesizer and song (see MidiClickChannels)
	private MidiClickChannels getClickChannels() {
		return new MidiClickChannels(this.hasDrums(), this.getPercussionChannelId());
	}

	// where the Count In clicks, as the Metronome does: on the drums of a synthesizer's sample clock that has them (the
	// TuxGuitar Synthesizer's built-in click, outside every sound chain), else on the song's percussion channel, else on
	// the player's own channel for the clicks
	public int getCountInChannelId() {
		return this.readLocked(() -> this.getClickChannels().clicks());
	}

	private boolean hasDrums() {
		MidiSampleClock clock = this.getSampleClock();
		return (clock != null && clock.hasDrums());
	}

	// the player's own channel for the clicks (see MidiClickChannels), opened and routed with the song's: a
	// synthesizer's drums play at the percussion channel's Volume and Balance as the channel would (a new channel's
	// without one); CLICKS is sent a new percussion channel's settings
	private void updateClickChannel(int own) throws MidiPlayerException {
		if( own == MidiSampleClock.DRUMS ){
			this.sendClick(this.click);
			TGChannel percussion = this.getSongManager().getPercussionChannel(this.getSong());
			TGChannel levels = (percussion != null ? percussion : this.getSongManager().getFactory().newChannel());
			this.getOutputTransmitter().sendControlChange(own, MidiControllers.VOLUME, (int)((this.getVolume() / 10.00) * levels.getVolume()));
			this.getOutputTransmitter().sendControlChange(own, MidiControllers.BALANCE, levels.getBalance());
		}
		if( own == MidiClickChannels.CLICKS ){
			this.updateChannel(this.newClickChannel());
		}
	}

	// a new percussion channel with the id CLICKS, in no song
	private TGChannel newClickChannel() {
		TGChannel channel = this.getSongManager().getFactory().newChannel();
		channel.setChannelId(MidiClickChannels.CLICKS);
		channel.setBank(TGChannel.DEFAULT_PERCUSSION_BANK);
		channel.setProgram(TGChannel.DEFAULT_PERCUSSION_PROGRAM);
		return channel;
	}

	public void updateChannels() throws MidiPlayerException {
		try {
			this.lock();

			int own = this.getClickChannels().own();
			List<Integer> channelIds = this.neededChannelIds(own);
			this.removeUnusedChannels(channelIds);
			this.openMissingChannels(channelIds);
			this.updateClickChannel(own);

			// Update channels
			Iterator<TGChannel> tgChannels = this.getSong().getChannels();
			while( tgChannels.hasNext() ){
				this.updateChannel(tgChannels.next());
			}
		} finally {
			this.unlock();
		}
	}

	// the ids of the channels the player routes to: the song's, then its own for the clicks when it needs one
	private List<Integer> neededChannelIds(int own) {
		List<Integer> channelIds = new ArrayList<Integer>();
		this.getSong().getChannels().forEachRemaining(channel -> channelIds.add(channel.getChannelId()));
		if( own != MidiClickChannels.NONE ){
			channelIds.add(own);
		}
		return channelIds;
	}

	// Remove the channels no longer needed, or no longer open in the synthesizer.
	// The router never holds a null channel: openMissingChannels adds only the ones the synthesizer opened.
	private void removeUnusedChannels(List<Integer> neededChannelIds) throws MidiPlayerException {
		Iterator<Integer> iterator = getChannelRouter().getMidiChannelIds().iterator();
		while( iterator.hasNext() ){
			int channelId = iterator.next().intValue();
			MidiChannel midiChannel = getChannelRouter().getMidiChannel(channelId);

			boolean removableChannel = (!neededChannelIds.contains(channelId) || !this.getSynthesizerProxy().isChannelOpen(midiChannel));
			if( removableChannel ){
				this.getSynthesizerProxy().closeChannel(midiChannel);
				this.getChannelRouter().removeMidiChannel(channelId);
			}
		}
	}

	// Open a channel for every needed one without one, when the synthesizer can open it.
	private void openMissingChannels(List<Integer> neededChannelIds) throws MidiPlayerException {
		List<Integer> channelIds = getChannelRouter().getMidiChannelIds();
		for( Integer channelId : neededChannelIds ){
			if(!channelIds.contains(channelId) ){
				MidiChannel midiChannel = this.getSynthesizerProxy().openChannel(channelId);
				if( midiChannel != null ){
					this.getChannelRouter().addMidiChannel(channelId, midiChannel);
				}
			}
		}
	}

	public void updateChannel(TGChannel channel) {
		try {
			this.lock();

			this.updateParameters(channel);
			this.updateProgram(channel);
			this.updateController(channel);
			this.updateDefaultControllers(channel);
		} finally {
			this.unlock();
		}
	}

	private void updateParameters(TGChannel tgChannel) {
		Map<String, String> parameters = new LinkedHashMap<String, String>();
		Iterator<TGChannelParameter> channelParameters = tgChannel.getParameters();
		while( channelParameters.hasNext() ){
			TGChannelParameter tgChannelParameter = channelParameters.next();
			parameters.put(tgChannelParameter.getKey(), tgChannelParameter.getValue());
		}
		if( tgChannel.isAudioChannel() ){
			parameters.put(MidiParameters.AUDIO_CHANNEL, Boolean.TRUE.toString());
		}
		this.sendParameters(tgChannel.getChannelId(), parameters);
	}

	// the parameters, in order, between the two SENDING_PARAMS that tell the channel they are all of them
	private void sendParameters(int channelId, Map<String, String> parameters) {
		this.runLocked(() -> {
			this.updateParameter(channelId, MidiParameters.SENDING_PARAMS, Boolean.TRUE.toString());
			parameters.forEach((key, value) -> this.updateParameter(channelId, key, value));
			this.updateParameter(channelId, MidiParameters.SENDING_PARAMS, Boolean.FALSE.toString());
		});
	}

	private void updateParameter(int channelId, String key, String value){
		try {
			this.lock();

			getOutputTransmitter().sendParameter(channelId, key, value);
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	private void updateProgram(TGChannel channel) {
		try {
			this.lock();

			this.updateProgram(channel.getChannelId(), channel.getBank(), channel.getProgram());
		} finally {
			this.unlock();
		}
	}

	private void updateProgram(int channelId, int bank, int program) {
		try {
			this.lock();

			if( bank >= 0 && bank <= 128 ){
				getOutputTransmitter().sendControlChange(channelId, MidiControllers.BANK_SELECT, bank);
			}
			if( program >= 0 && program <= 127 ){
				getOutputTransmitter().sendProgramChange(channelId, program);
			}
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	private void updateController(TGChannel channel) {
		try{
			this.lock();

			int volume = (int)((this.getVolume() / 10.00) * channel.getVolume());
			int balance = channel.getBalance();
			int chorus = channel.getChorus();
			int reverb = channel.getReverb();
			int phaser = channel.getPhaser();
			int tremolo = channel.getTremolo();

			updateController(channel.getChannelId(),volume,balance,chorus,reverb,phaser,tremolo,127);
		} finally {
			this.unlock();
		}
	}

	private void updateController(int channelId, int volume, int balance, int chorus, int reverb, int phaser, int tremolo, int expression) {
		try{
			this.lock();

			getOutputTransmitter().sendControlChange(channelId,MidiControllers.VOLUME,volume);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.BALANCE,balance);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.CHORUS,chorus);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.REVERB,reverb);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.PHASER,phaser);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.TREMOLO,tremolo);
			getOutputTransmitter().sendControlChange(channelId,MidiControllers.EXPRESSION,expression);
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	private void updateDefaultControllers(TGChannel tgChannel){
		try {
			this.lock();

			getOutputTransmitter().sendControlChange(tgChannel.getChannelId(),MidiControllers.RPN_MSB,0);
			getOutputTransmitter().sendControlChange(tgChannel.getChannelId(),MidiControllers.RPN_LSB,0);
			getOutputTransmitter().sendControlChange(tgChannel.getChannelId(),MidiControllers.DATA_ENTRY_MSB,12);
			getOutputTransmitter().sendControlChange(tgChannel.getChannelId(),MidiControllers.DATA_ENTRY_LSB, 0);
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void updateTracks() {
		try{
			this.lock();

			this.anySolo = false;

			Iterator<TGTrack> tracksIt = this.getSong().getTracks();
			while( tracksIt.hasNext() ){
				TGTrack track = tracksIt.next();
				this.updateTrack(track);
				this.anySolo = ((!this.anySolo)?track.isSolo():this.anySolo);
			}

			this.afterUpdate();
		} finally {
			this.unlock();
		}
	}

	private void updateTrack(TGTrack track) {
		try{
			this.lock();

			this.getSequencer().setMute(track.getNumber(),track.isMute());
			this.getSequencer().setSolo(track.getNumber(),track.isSolo());
		}catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	private void afterUpdate(){
		try {
			this.lock();

			this.getSequencer().setSolo(this.infoTrack,this.anySolo);
			this.getSequencer().setSolo(this.metronomeTrack,(isMetronomeEnabled() && this.anySolo));
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public boolean isMetronomeEnabled() {
		return this.metronomeEnabled;
	}

	// the click sound Count In and the Metronome play (the Metronome's from the next sequence made)
	public MidiClick getClick() {
		return this.click;
	}

	// the drums of a synthesizer that has them (see sendClick) are told it at once
	public void setClick(MidiClick click) {
		this.click = click;
		this.sendClick(click);
	}

	public String getClickSoundsFolder() {
		return this.clickSoundsFolder;
	}

	// where the user's own click sounds are, told the drums of a synthesizer that has them at once
	public void setClickSoundsFolder(String folder) {
		this.clickSoundsFolder = folder;
		this.sendClick(this.click);
	}

	// the drums of a synthesizer that has them (the TuxGuitar Synthesizer's built-in click), when open, are told the
	// click: its sounds and volume, and the folder of the user's own sounds (see MidiClick.toParameters; the offline
	// drums are told the same, see TGDrumTap); a port plays a click's drum note at its velocity, and is told nothing
	void sendClick(MidiClick click) {
		this.runLocked(() -> {
			if( this.hasDrums() ){
				this.sendParameters(MidiSampleClock.DRUMS, click.toParameters(this.clickSoundsFolder));
			}
		});
	}

	// Settings' Try, on a thread of its own: beat 1 of the click, then an other beat a moment later, on the channel
	// Count In clicks on; the player's click stays as it was (see MidiClickTry)
	public void tryClick(MidiClick click) {
		TGThreadManager.getInstance(this.context).start(() -> new MidiClickTry(this, click).play());
	}

	// sends the click's notes to the channel, as Count In does
	void sendClickNote(int channelId, MidiClick click, boolean accented) throws MidiPlayerException {
		int note = click.getNote(channelId, accented);
		int velocity = click.getVelocity(channelId, accented);
		this.getOutputTransmitter().sendNoteOn(channelId, note, velocity, -1, false);
		this.getOutputTransmitter().sendNoteOff(channelId, note, velocity, -1, false);
	}

	public void setMetronomeEnabled(boolean metronomeEnabled) {
		try {
			this.lock();

			this.metronomeEnabled = metronomeEnabled;
			this.getSequencer().setMute(this.metronomeTrack,!isMetronomeEnabled());
			this.getSequencer().setSolo(this.metronomeTrack,(isMetronomeEnabled() && this.anySolo));
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void playBeat(TGBeat beat) {
		try {
			this.lock();

			List<TGNote> notes = new ArrayList<TGNote>();
			for( int v = 0; v < beat.countVoices(); v ++){
				notes.addAll( beat.getVoice(v).getNotes() );
			}
			this.playBeat(beat.getMeasure().getTrack(), notes);
		} finally {
			this.unlock();
		}
	}

	public void playBeat(TGTrack track, List<TGNote> notes) {
		try {
			this.lock();

			TGChannel tgChannel = this.getSongManager().getChannel(getSong(), track.getChannelId());
			if( tgChannel != null ){
				final int channelId = tgChannel.getChannelId();
				final int bank = tgChannel.getBank();
				final int program = tgChannel.getProgram();
				final int volume = (int)((this.getVolume() / 10.00) * tgChannel.getVolume());
				final int balance = tgChannel.getBalance();
				final int chorus = tgChannel.getChorus();
				final int reverb = tgChannel.getReverb();
				final int phaser = tgChannel.getPhaser();
				final int tremolo = tgChannel.getTremolo();
				final int size = notes.size();
				final int[][] beat = new int[size][2];
				for(int i = 0; i < size; i ++){
					TGNote note = notes.get(i);
					beat[i][0] = track.getOffset() + (note.getValue() + track.getStrings().get(note.getString() - 1).getValue());
					beat[i][1] = note.getVelocity();
				}

				TGThreadManager.getInstance(this.context).start(new Runnable() {
					public void run() {
						MidiPlayer.this.playBeat(channelId, bank, program, volume, balance, chorus, reverb, phaser, tremolo, beat);
					}
				});
			}
		} finally {
			this.unlock();
		}
	}

	public void playBeat(int channelId, int bank, int program, int volume, int balance, int chorus, int reverb, int phaser, int tremolo, int[][] beat) {
		this.playBeat(channelId, bank, program, volume, balance, chorus, reverb, phaser, tremolo, beat,500,0);
	}

	public void playBeat(int channelId, int bank, int program, int volume, int balance, int chorus, int reverb, int phaser, int tremolo, int[][] beat, long duration, int interval) {
		try {
			this.updateChannels();

			Object sync = new Object();

			for(int[] note : beat){
				this.getOutputTransmitter().sendNoteOn(channelId,note[0], note[1], -1, false);

				if( interval > 0 ){
					synchronized (sync) {
						sync.wait(interval);
					}
				}
			}

			synchronized (sync) {
				sync.wait(duration);
			}

			for(int[] note : beat){
				this.getOutputTransmitter().sendNoteOff(channelId,note[0], note[1], -1, false);
			}
		} catch (Throwable throwable) {
			throwable.printStackTrace();
		}
	}

	public int getPercussionChannelId(){
		try {
			this.lock();

			TGChannel percussion = this.getSongManager().getPercussionChannel(this.getSong());
			return (percussion != null ? percussion.getChannelId() : -1);
		} finally {
			this.unlock();
		}
	}

	public boolean loadSequencer(MidiSequencer sequencer){
		try {
			this.lock();

			this.closeSequencer();
			this.sequencer = sequencer;
			this.sequencer.open();
			this.sequencer.setTransmitter( getOutputTransmitter() );
		} catch(Throwable throwable){
			this.sequencer = null;

			return false;
		} finally {
			this.unlock();
		}
		return true;
	}

	public boolean loadOutputPort(MidiOutputPort port){
		try {
			this.lock();

			this.closeOutputPort();
			this.outputPort = port;
			this.outputPort.open();
			this.getSynthesizerProxy().setMidiSynthesizer(this.outputPort.getSynthesizer());
		} catch(Throwable throwable) {
			this.outputPort = null;

			return false;
		} finally {
			this.unlock();
		}
		return true;
	}

	public void openOutputPort(String key) {
		try {
			this.lock();

			this.openOutputPort(key, false);
		} finally {
			this.unlock();
		}
	}

	public void openOutputPort(String key, boolean tryFirst) {
		try {
			this.lock();

			this.outputPortKey = key;
			this.openOutputPort(listOutputPorts(),tryFirst);
		} finally {
			this.unlock();
		}
	}

	public void openOutputPort(List<MidiOutputPort> ports, boolean tryFirst) {
		try {
			this.lock();

			this.reopenOutputPort(ports);
			if(getOutputPort() == null && !ports.isEmpty() && tryFirst){
				this.loadOutputPort(ports.get(0));
			}
		} catch(Throwable throwable){
			throwable.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	// when the port of the chosen key is not the open one, opens it instead
	private void reopenOutputPort(List<MidiOutputPort> ports){
		if(this.outputPortKey == null || this.isOutputPortOpen(this.outputPortKey)){
			return;
		}
		this.closeOutputPort();
		for(MidiOutputPort port : withKey(ports, this.outputPortKey)){
			if(this.loadOutputPort(port)){
				return;
			}
		}
	}

	private static <T extends MidiDevice> List<T> withKey(List<T> devices, String key){
		List<T> matching = new ArrayList<T>();
		for(T device : devices){
			if(device.getKey().equals(key)){
				matching.add(device);
			}
		}
		return matching;
	}

	public void openSequencer(String key) {
		try {
			this.lock();

			this.openSequencer(key, false);
		} finally {
			this.unlock();
		}
	}

	public void openSequencer(String key, boolean tryFirst) {
		try {
			this.lock();

			this.sequencerKey = key;
			this.openSequencer(listSequencers(),tryFirst);
		} catch(Throwable throwable){
			throwable.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public void openSequencer(List<MidiSequencer> sequencers ,boolean tryFirst) throws MidiPlayerException {
		try {
			this.lock();

			this.reopenSequencer(sequencers);
			if(getSequencer() instanceof MidiSequencerEmpty && !sequencers.isEmpty() && tryFirst){
				this.loadSequencer(sequencers.get(0));
			}
		} catch(Throwable throwable){
			throw new MidiPlayerException(throwable.getMessage(),throwable);
		} finally {
			this.unlock();
		}
	}

	// when the sequencer of the chosen key is not the open one, opens it instead
	private void reopenSequencer(List<MidiSequencer> sequencers) throws MidiPlayerException {
		if(this.sequencerKey == null || this.isSequencerOpen(this.sequencerKey)){
			return;
		}
		this.closeSequencer();
		for(MidiSequencer sequencer : withKey(sequencers, this.sequencerKey)){
			if(this.loadSequencer(sequencer)){
				return;
			}
		}
	}

	public List<MidiOutputPort> listOutputPorts() {
		try {
			this.lock();

			List<MidiOutputPort> ports = new ArrayList<MidiOutputPort>();
			Iterator<MidiOutputPortProvider> it = this.outputPortProviders.iterator();
			while(it.hasNext()){
				try{
					MidiOutputPortProvider provider = it.next();
					ports.addAll(provider.listPorts());
				}catch(Throwable throwable){
					throwable.printStackTrace();
				}
			}
			return ports;
		} finally {
			this.unlock();
		}
	}

	public List<MidiSequencer> listSequencers(){
		try {
			this.lock();

			List<MidiSequencer> sequencers = new ArrayList<MidiSequencer>();
			Iterator<MidiSequencerProvider> it = this.sequencerProviders.iterator();
			while(it.hasNext()){
				try{
					MidiSequencerProvider provider = it.next();
					sequencers.addAll(provider.listSequencers());
				}catch(Throwable throwable){
					throwable.printStackTrace();
				}
			}
			return sequencers;
		} finally {
			this.unlock();
		}
	}

	public void closeSequencer() throws MidiPlayerException{
		try{
			this.lock();

			if( this.isRunning()){
				this.stop();
			}
			if( this.sequencer != null) {
				this.sequencer.close();
				this.sequencer = null;
			}
		} catch(Throwable throwable){
			throw new MidiPlayerException(throwable.getMessage(),throwable);
		} finally {
			this.unlock();
		}
	}

	public void closeOutputPort(){
		try {
			this.lock();

			if( this.isRunning()){
				this.stop();
			}
			if( this.outputPort != null) {
				this.closeChannels();
				this.getSynthesizerProxy().setMidiSynthesizer(null);
				this.outputPort.close();
				this.outputPort = null;
			}
		} catch(Throwable throwable){
			throwable.printStackTrace();
		} finally {
			this.unlock();
		}
	}

	public boolean isSequencerOpen(String key){
		try {
			this.lock();

			if( key != null){
				String currentKey = getSequencer().getKey();
				if(currentKey == null){
					return false;
				}
				return currentKey.equals(key);
			}
			return false;
		} finally {
			this.unlock();
		}
	}

	public boolean isOutputPortOpen(String key){
		try {
			this.lock();

			if( key != null && getOutputPort() != null ){
				String currentKey = getOutputPort().getKey();
				if(currentKey == null){
					return false;
				}
				return currentKey.equals(key);
			}
			return false;
		} finally {
			this.unlock();
		}
	}

	public void addOutputPortProvider(MidiOutputPortProvider provider) throws MidiPlayerException {
		try {
			this.lock();

			this.addOutputPortProvider(provider, this.isTryOpenFistDevice());
		} finally {
			this.unlock();
		}
	}

	public void addOutputPortProvider(MidiOutputPortProvider provider, boolean tryFirst) throws MidiPlayerException {
		try {
			this.lock();

			this.outputPortProviders.add(provider);
			this.openOutputPort(provider.listPorts(),tryFirst);
		} finally {
			this.unlock();
		}
	}

	public void addSequencerProvider(MidiSequencerProvider provider) throws MidiPlayerException {
		try {
			this.lock();

			this.addSequencerProvider(provider, this.isTryOpenFistDevice());
		} finally {
			this.unlock();
		}
	}

	public void addSequencerProvider(MidiSequencerProvider provider, boolean tryFirst) throws MidiPlayerException {
		try {
			this.lock();

			this.sequencerProviders.add(provider);
			this.openSequencer(provider.listSequencers(), tryFirst);
		} finally {
			this.unlock();
		}
	}

	public void removeOutputPortProvider(MidiOutputPortProvider provider) throws MidiPlayerException {
		try {
			this.lock();

			this.outputPortProviders.remove(provider);

			MidiOutputPort current = getOutputPort();
			if( current != null ){
				Iterator<MidiOutputPort> it = provider.listPorts().iterator();
				while(it.hasNext()){
					MidiOutputPort port = it.next();
					if(port.getKey().equals(current.getKey())){
						closeOutputPort();
						break;
					}
				}
			}
		} finally {
			this.unlock();
		}
	}

	public void removeSequencerProvider(MidiSequencerProvider provider) throws MidiPlayerException {
		try {
			this.lock();

			this.sequencerProviders.remove(provider);

			MidiSequencer current = getSequencer();
			if(!(current instanceof MidiSequencerEmpty)){
				Iterator<MidiSequencer> it = provider.listSequencers().iterator();
				while(it.hasNext()){
					MidiSequencer sequencer = it.next();
					if(current.getKey().equals(sequencer.getKey())){
						closeSequencer();
						break;
					}
				}
			}
		} finally {
			this.unlock();
		}
	}

	public void addListener(TGEventListener listener){
		TGEventManager.getInstance(this.context).addListener(MidiPlayerEvent.EVENT_TYPE, listener);
	}

	public void removeListener(TGEventListener listener){
		TGEventManager.getInstance(this.context).removeListener(MidiPlayerEvent.EVENT_TYPE, listener);
	}

	public void notifyStarted(){
		TGEventManager.getInstance(this.context).fireEvent(new MidiPlayerEvent(MidiPlayerEvent.NOTIFY_STARTED));
	}

	public void notifyStopped(){
		TGEventManager.getInstance(this.context).fireEvent(new MidiPlayerEvent(MidiPlayerEvent.NOTIFY_STOPPED));
	}

	public void notifyCountDownStarted(){
		TGEventManager.getInstance(this.context).fireEvent(new MidiPlayerEvent(MidiPlayerEvent.NOTIFY_COUNT_DOWN_STARTED));
	}

	public void notifyCountDownStopped(){
		TGEventManager.getInstance(this.context).fireEvent(new MidiPlayerEvent(MidiPlayerEvent.NOTIFY_COUNT_DOWN_STOPPED));
	}

	public void notifyLoop(){
		TGEventManager.getInstance(this.context).fireEvent(new MidiPlayerEvent(MidiPlayerEvent.NOTIFY_LOOP));
	}

	public MidiInstrument[] getInstruments(){
		return TGMessagesManager.getInstruments();
	}

	public MidiPercussionKey[] getPercussionKeys(){
		return TGMessagesManager.getMidiPercussionKeys();
	}

	public int getLoopSHeader() {
		return this.loopSHeader;
	}

	public int getLoopEHeader() {
		return this.loopEHeader;
	}

	public long getLoopSPosition() {
		return this.loopSPosition;
	}

	public boolean isTryOpenFistDevice() {
		return tryOpenFistDevice;
	}

	public void setTryOpenFistDevice(boolean tryOpenFistDevice) {
		this.tryOpenFistDevice = tryOpenFistDevice;
	}

	public TGSongManager getSongManager(){
		return TGDocumentManager.getInstance(this.context).getSongManager();
	}

	public TGSong getSong(){
		return TGDocumentManager.getInstance(this.context).getSong();
	}

	public MidiPlayerMode getMode(){
		if( this.mode == null){
			this.mode = new MidiPlayerMode();
		}
		return this.mode;
	}

	public MidiPlayerCountDown getCountDown(){
		if( this.countDown == null ){
			this.countDown = new MidiPlayerCountDown(this);
		}
		return this.countDown;
	}

	public MidiTransmitter getOutputTransmitter(){
		if (this.outputTransmitter == null) {
			this.outputTransmitter = new MidiTransmitter();
			this.outputTransmitter.addReceiver(getChannelRouter().getId(), getChannelRouter());
		}
		return this.outputTransmitter;
	}

	public MidiOutputPort getOutputPort(){
		return this.outputPort;
	}

	public MidiChannelRouter getChannelRouter(){
		if (this.channelRouter == null) {
			this.channelRouter = new MidiChannelRouter();
		}
		return this.channelRouter;
	}

	private MidiSampleClock getSampleClock(){
		MidiSynthesizer synthesizer = this.getSynthesizerProxy().getMidiSynthesizer();
		return (synthesizer instanceof MidiSampleClock ? (MidiSampleClock) synthesizer : null);
	}

	public MidiSynthesizerProxy getSynthesizerProxy(){
		if (this.synthesizerProxy == null) {
			this.synthesizerProxy = new MidiSynthesizerProxy();
		}
		return this.synthesizerProxy;
	}

	public MidiSequencer getSequencer(){
		if (this.sequencer == null) {
			this.sequencer = new MidiSequencerEmpty();
		}
		return this.sequencer;
	}

	public static MidiPlayer getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, MidiPlayer.class.getName(), MidiPlayer::new);
	}

	public void setSelection(TGBeat start, TGBeat end) {
		this.isNewSelection = (this.selectionStartBeat!=start || this.selectionEndBeat!=end);
		this.selectionStartBeat = start;
		this.selectionEndBeat = end;
	}
}
