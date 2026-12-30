# Audio features (BDD with Cucumber): audio tracks, line-in recording, VST3 hosting

Specification of audio tracks, line-in recording, VST3 effects and instruments, keeping audio in sync, saving and
exporting it. It is written ahead of the implementation: a scenario not implemented yet is tagged `@planned` (on the
scenario, on an `Examples` block, or on the whole feature), and the normal run leaves it out
(`src/test/resources/junit-platform.properties`). Remove the tag from a scenario when you start implementing it. The
normal run also leaves out `@detector` scenarios, which hear takes with the real note detector (see the Scoring
glossary for how to run them).
Implemented so far, rendered offline on the Test Interface: `tracks/audio_tracks`, `recording/takes`,
`recording/recording_line_in`, `plugins/hosting_vst3_plugins` and `sync/keeping_audio_in_sync`, but for the scenarios
still tagged `@planned` in them: takes, General MIDI programs, the mix, time-stretching, input channels and levels, the
round trip, refusals during a recording, Count In, monitoring, sound chains of VST3 effects and instruments in their
helper processes, and plugin delay compensation. Interleaved practice (`practice/interleaved_practice`) is implemented
up to choosing the turns, without sound: lib's `app.tuxguitar.practice` (units, fixed groups, the pool, the weight rule,
the chooser, seeded through `java.util.SplittableRandom`, since `java.util.Random` starts nearly alike for nearby seeds)
and the difficulty flag (`TGMeasureHeader.getDifficulty`, the undoable `TGChangeDifficultyAction`, saved as
`<difficulty>` in format 2.0), and a session played offline (`TGPractiseAction`: the turns back to back on a timeline
of turns, `TGTimeline.of` and `TGTurn`, each its own Count In then its unit's measures once each in score order,
`TGSongTime.unit`; a turn that another follows ends its notes there, as does a measure the next one in song order does
not follow (the song's end, where a loop jumps back); a measure no pass of the song reaches plays in its
unit too, its events parsed alone; with the interval clock, offline and live, lib's `TGPracticeSchedule` plans each
turn as it is chosen, the one place that decides its passes, the last turn and its Count In clicks
(`TGPracticeCourse.clicks`: with the session's "Count In before each turn" on, as long as the player's Count In whether
on or not, `MidiPlayerCountDown.clicks`; none with it off), and each pass is a turn of the timeline,
`TGTurn.planned`: the first opens the practice turn after the break the turn before planned, its silence placed before
it, `TGTurn.afterBreak`, through which plugins are told and TuxGuitar reports the turn's first measure as in its Count
In; the others continue it, `TGTurn.continuing`, each pass's start a jump), and live: lib's `MidiPlayer.practise` plays the session through the player's
sequencer, with or without this module (`MidiPractice`: the turns one after the other in the sequence's ticks, each
its passes as the session's one schedule plans it, a pass a `MidiPracticeTurn` that `MidiSequenceParser.parseTurn`
makes, its Count In clicks in the sequence at its first measure's tempo; a turn's first pass holds the break before
it, its seconds in ticks at that tempo and the session's percent, the tempo set where the break starts; the next turn
chosen ahead and laid, all its passes, once the one before has started, a turn starting where its break does, the
chooser told then so that a cycle opened ahead takes the weights it starts with, `TGPracticeChooser.ahead`/`started`;
the player reports the song's tick, a turn's first measure all through its break and Count In, and lib's
`MidiSongTicks` maps it to itself during a session; `MidiPlayer.getPracticeTurn` gives the turn shown as data,
`TGPracticeTurn`, which the app words: its number and unit, of how many turns, or, timed (`isTimed`), whether it is the
break before the turn (`isBreak`) and the seconds left to the turn's end or in the break, rounded up,
`getSecondsLeft`). Live, an audio track's takes play the turns as offline: the takes' live timeline (`TGLiveTimeline`)
plays the passes the sequence holds so far (`MidiPlayer.getPracticeTurns`, read without the player's lock), each made
by `TGTurn.unit` as offline, a turn's first pass `TGTurn.afterBreak`, the others `TGTurn.continuing` (`TGLiveTurns`), on one
timeline from the session's first turn, and maps the transport's quarter notes (the sequence's)
to the song's; a turn laid while the one before plays joins that timeline, so a turn's end crossfades as offline.
Stop ends a live session, Pause keeps it and Play then plays the paused pass again from a Count In, then the turn's
passes left, or, paused in a break, the next turn's Count In at once (`MidiPractice.play`), moving the position ends it and the song plays on from there, and the session ending stops the
player; a sequencer that cannot take turns added while it plays (`MidiSequencer.takesEventsWhilePlaying`: only
TuxGuitar's own can) refuses a session: editor-utils' `TGPracticeEdits` (installed by the app) ends the
session under way (`TGPracticeUnderWay`) on any edit but those it keeps going through (`TGPracticeEdits.keeps`: a
flag, mute and solo, a marker added, changed or removed, and the undo and redo of each; an undo step is judged by
the edits in it, `TGUndoableGroup`, since the desktop joins an action's edits and those of the actions it runs in one
step, and the session goes on only when it keeps them all), and checks a flag, its undo and its redo against the
session's chooser, refusing one the next cycles could not play; it also tells the app which
edits to refuse while playing (`TGPracticeEdits.disables`: during a session, playing or paused, all but a flag, the
undo or redo of an edit it keeps going through and a move of the caret) and which menu items and toolbar buttons to
grey out (`TGPracticeEdits.greys`: those of the actions it refuses during a session, paused too); during a session
moving the caret moves only the caret (`TGPracticeCaret.movesPlayer`: the caret, also by a measure with Measure
First, Previous, Next and Last, moves the player only while the song plays outside a session). The marker actions and
their undoable edit are editor-utils' (`TGUpdateMarkerAction`, `TGRemoveMarkerAction`, `TGUndoableMarkerGeneric`).
Record is refused during a session, saying why (`TGAudioStatus.practiceRefusal`, which `TGRecordAction` throws as a
`TGActionException`), and `TGAudioStatus.canRecord` is false then, so Tools > Record is greyed out. Every refusal of interleaved practice and click-up (`TGPracticeRefusal`, the Record refusal, the sequencer's) is said as TuxGuitar's language says its message (`transport.practice.refusal.*`, `transport.click-up.refusal.*`, the parts it names too: a unit's noun, the unit or block, the tempo, the mode), English where a language lacks it. The desktop starts a session with editor-utils' `TGTransportPractiseAction` (Transport > Play Mode > Interleaved Practice).
Live practice scenarios play on the live device as the
other live scenarios do (`LivePractisingSteps`). A note held when the player stops, pauses or moves ends there, on a
VST3 instrument too: VST3 has no All Notes Off, so `TGVst3InstrumentProcessor` sends a note off for each note it
started and has not stopped when All Notes Off or All Sound Off reaches it (these notes rang on before); offline, a note
ending where the song ends or a loop jumps back goes off there (`TestGeneralMidiRender`; it rang on before). Export is implemented headless (TGAudioExporter in this module), in
WAVE 16/24-bit/float, AIFF 16-bit and AU 16-bit (`TGExportFormat.offered`); an installed app's audio export writes
through it (`TGAudioExport`, synth-core's `TGSynthAudioExporter` extension: the desktop's File > Export audio offers
those formats when the audio plugin is installed). Saving is implemented in lib's TuxGuitar file format (format 3.0: a
`TGAudio` node in content.xml, each take a 32-bit float wave entry `takes/<id>.wav` written by this module's
`TGTakeWave`) and `TGAudioSaving.install`, which gives the take codec to the reader and writer and stores each VST3
plugin's state before the write action. A plugin may keep parts of its state apart (its resources: the helper tells it
so through the state's stream, the `IStreamAttributes` integer "TuxGuitar.apart", and it sets each part as a binary
attribute it names, protocol version 5); a sound chain's element keeps each as a shared channel parameter value (lib's
`TGChannelParameter.SHARED`), which a TuxGuitar file keeps once however many elements hold it (`TGSharedValues`: a
`TGSharedValues` node in content.xml, format 2.0 and 3.0 alike; an older version reads the reference as the value, and
a file whose node went opens without those values). Woodshed Guitar keeps its profile's contents apart, so a capture
several tracks play is stored once; in another program its state holds them, as before. Play waits for the plugins of
the song's chains that restore their state in the background (a profile loading): a VST3 plugin tells its host so
through the standard `IProgress` (type `AsyncStateRestoration`), the helper hears it and tells it with each plugin's
timing (its latency, its tail, and that flag; a request of its own asks for it, protocol version 7), and its processor
is busy meanwhile (`TGVst3Processor.isBusy`), which lib's player already waits for before it starts (as it waits for a
soundfont's instruments to load); a plugin restoring for 5 seconds (`TGVst3Instance.RESTORING_WAIT`, from when it was
first heard) is no longer waited for, so Play starts anyway. Then, while one still restores, an app shows a quiet hint
(`TGLoadingHint`, read as often as the app likes; the desktop shows it in a status line at the foot of the main window,
which is hidden otherwise): "<plugin> is still loading <what>", what being the description the plugin gave
`IProgress::start` (Woodshed Guitar gives the file of the profile it loads; a load given while one is under way begins
the restoration again with its own file), or "its sound" when it gave none, until that plugin has finished or no longer
runs; said as TuxGuitar's language says the messages `audio.loading-hint` and `audio.loading-hint.sound`
(common/resources/lang, through lib's `TGMessagesManager`, English where a language lacks them; the features set a
language's messages with "TuxGuitar's language says ..."). Every text shown to the user goes through those translation
files: the refusals to open a plugin or its editor (`audio.plugin.refusal.*`), the lines of the VST3 scan
(`audio.scan.*`, the capture players' names `audio.capture-player.*`), an audio track's source (`audio.source.takes`),
a take file's refusals (`audio.take.refusal.*`) and the audio device's description (`audio.device.*`) too, and the
reasons TuxGuitar gives that the VST3 host failed (`audio.vst3-host.*`: it stopped, did not answer, did not start, or none is configured), which
the log keeps in English (TGVst3Exception: its message logged, its localized message shown); what to do when Record is refused
(`audio.record.refusal.*`, said on the app's status line for 5 seconds or until its cause no longer holds, TGStatusHint; logged in English); the reasons they quote
from a plugin's host process, the audio library or the device stay as those gave them. Logs stay English, but for a
text shown to the user that a log line quotes (an action's refusal, the scan), which it quotes as shown. The helper
tells that description with the plugin's timing too (protocol version 8). Play that waited until the plugins were ready shows no hint. The player's position
is the one the output sounds: live, lib's sequencer on the synthesizer's clock reports the tick the output sounds
(chains' latency plus output latency behind what it schedules); offline, `TGReportedPositions` reports it block by
block the same way (through every turn's Count In it stays on the turn's first tick, as live, where a Count In is a
timer before the sequencer). An app installs all this with `TGLiveAudio.install` and plays through `TGLiveAudio`: it loads the
native backend from the native folder, opens the devices `TGAudioSettings` choose (host API and device names, input
channels; a device left at its default is the chosen host API's own, on ASIO the other side's device; the recording
offset is that combination's own, `TGRecordingOffsets`)
at the synthesizer's rate, makes that device the session's, meters and monitors through it
(`TGLiveInput`), and the TuxGuitar Synthesizer plays through it (synth-core's `TGSynthOutput`), the device's output
latency reaching `TGSynthModel.setOutputLatency`; without a device it says why and the synthesizer plays its own way.
The desktop does so in its audio plugin (`desktop/TuxGuitar-audio-ui`: settings, Record, arming, adding an audio track,
a Recording window showing `TGAudioStatus` (recording state, Record only when it can start, the armed tracks' input
meters), a track's monitoring and input channels picked through `TGInputChoice`; see the plugin for what it does not
offer yet). Without a device, or with a default one standing in for the input chosen, Record stops what plays and looks
for the devices connected now (`TGLiveAudio.lookForInput`); it is refused if the input is still missing
(`INPUT_MISSING`, which names it) or there is still no device. Opening the settings looks for them too, unless the device
is busy (`lookAgain`). An input channel the device did not open captures silence. The
Count In / Metronome click is a TuxGuitar setting kept in the app's configuration (`MidiClick.read`/`write`). Plugin editors are implemented headless: `TGLivePlugins` knows each VST3 plugin of a
sound chain as it runs (a live render's, else one kept open for its element), opens its own editor or TuxGuitar's
parameter editor (`TGOpenPluginEditorAction`), and turns one gesture or preset in it into one
`TGSetPluginStateAction` when an app drains it on the thread that edits the song (the audio thread only notes it). A
change outside a gesture (a capture loaded: the plugin says it is dirty) or its own editor's window hidden by its close
box is drained the same way, unless the song already holds that state (`TGVst3Gestures`). A running plugin sent its
element again unchanged (each Play, each change of any chain) keeps what its editor did that the song has not taken
(`TGVst3Instance.restore`).
An installed app's synthesizer runs VST3 effects and instruments and tells `TGLivePlugins` each time a channel's chain
changes (synth-core's `TGSynthChannelListener`), so editors open on the plugin that sounds (an editor opened before
the synthesizer runs a plugin just added waits for it, at most 5 s) and close when it stops; TuxGuitar's parameter
editor reads its plugin again each time the chain runs again (a change, an undo, a redo) and tells its watcher; saving
takes an enabled running plugin's state. An editor that cannot open is refused saying why, naming the element (a
`TGActionException`, which the desktop shows in an error message): a source that is no VST3 plugin, a plugin the host
cannot open (with the host's reason, which `TGVst3PluginProcessor.getProblem` keeps), an editor the host fails to open.
A plugin's own editor is a window of the host process, shown in front, sized for the plugin's view; on Windows the window
given to `TGOpenPluginEditorAction` (`ATTRIBUTE_OWNER`: the desktop gives its main window) owns it, so it stays in front
of TuxGuitar, minimises with it and has no taskbar button; Edit on an open editor brings it to the front, and its close
box hides it. Its caption names the plugin and the track it was opened for ("Test Gain – Track 1"). The host is
per-monitor DPI aware: the view is told its screen's scale, also when the window goes to another screen; a view can ask
for another size (IPlugFrame), and only a view that can be resized gets a border to drag, within the sizes it accepts.
The host dispatches its windows' messages and still answers while a plugin's editor runs a loop of its own (a file
dialog) or waits on TuxGuitar's window; a plugin or editor closed meanwhile goes once that loop has returned. Linux and
macOS open no editor of a plugin's own yet.
`TGLiveAudio.load` also configures VST3 hosting (the host process in
the native folder, the system's VST3 folders, `TGVst3Folders.standard`). `TGLiveAudio.scanPlugins` scans them and keeps
the report the user sees (`TGPluginScan`): the effects and instruments found, the NAM captures (`.nam`) in the folders
with which plugin plays them (the capture players it recognises, `TGCapturePlayer`: Gateway, the TONE3000 plugin, the
old Neural Amp Modeler, by name only, since a scan reads no vendor; only the old one's name is confirmed), each module
the host refused with its reason (`TGVst3Hosting.getSkipped`), the folders.
The desktop maps the sound-chain actions,
offers Tools > Sound Chain... (`TGSoundChainRows`; its status shows the last scan's report), scans the VST3 folders at
startup and drains gestures every 50 ms;
Tools > Record and Audio Track Settings... grey when they cannot apply (a core enabled check on custom tools). Its
parameter window (a slider per parameter, for a plugin without its own editor) follows that editor: it shows the
values again after an undo or redo, and closes once the plugin no longer runs. Count In
and the Metronome click the built-in click outside every sound chain (synth-core's `ClickProcessor`):
offline (`TGMetronome`, `TGDrumTap`), and live on the TuxGuitar Synthesizer's own drums (the channel
`MidiSampleClock.DRUMS`, at the percussion channel's Volume and Balance, delayed by plugin delay compensation like the
tracks), whether or not the song has a percussion channel; with another MIDI Port the Metronome is still the
sequencer's metronome track on the percussion channel, and Count In clicks on the percussion channel as before, both
the click sound's drum note. Beat 1 is accented, decided once for the Metronome (lib's `MidiClick.isAccented`: each
measure's first beat, as its time signature says) and once for Count In (`MidiClick.isCountInAccented`): Count In
counts backwards from where playing starts, in the time signature of the measure it starts in, so its accents fall on
the bar lines before the downbeat (6 clicks before 4/4 sound "3 4 | 1 2 3 4", 2 before 3/4 "2 3", unaccented). A
start on another beat is led into that beat, as a musician counts in to a pickup (4 clicks before beat 3 sound
"3 4 | 1 2"), which also covers a click-up step of beats; a start between two beats has no click on a beat of the
song, so its first click is accented, then the first of each measure's worth after it, as before. One rule live (the
parser's practice turns, Count In's timer) and offline (`TGMetronome`, `TGCountIn`, practice turns included); on the drums the note says it (`MidiClick.ACCENTED`, 76, or `PLAIN`, 77), and any
other channel gets the drum note on every beat, so another MIDI Port is unchanged. A song without a percussion channel clicks
on a channel of the player's own that is not in the song (`MidiClickChannels`, lib): the TuxGuitar
Synthesizer's drums, else a new percussion channel (bank 128, Volume 127, Balance 64), General MIDI
channel 10 on any other MIDI Port. These scenarios play on the TuxGuitar Synthesizer, so lib's and gm-utils' unit tests
cover it (`TestMidiPlayerMetronome`, `TestMidiPlayerCountDown`, `TestClicksOnAPort`), and the UAT page "Count In and
Metronome without a percussion track" what is heard. A bend carries its exact semitones next to
its 7-bit value, and a VST3 instrument tunes the note of the bent string alone. Entering a note sounds it
(`TGNoteEntry.install`, a headless twin of the desktop's note controller: an app installs one of the two). "Live"
scenarios play through the player on a live synthesizer of the scenario, which plays through the live audio device
(`TGLiveDevice`) on a double of the native backend (`TestBackend`) driven a block at a time (`LivePlay`,
`LiveOutput`). Live, an audio track's takes play as its channel's source on the TuxGuitar Synthesizer (`TGLiveTakes`,
installed like `TGNoteEntry`), rendered a block at a time as offline, and so does its monitored input, undelayed by
plugin delay compensation; while the live device runs, the armed tracks are metered and kept monitored while stopped
(`TGLiveInput.install`). The takes play late by plugin delay compensation, but a monitored input the track starts
playing with sounds from the very first sample of play, going on as it did while stopped. On the live device the record action records live (`TGLiveRecording`): it keeps all the
input from its start, follows what the transport plays a block at a time, and once the player has stopped and one
round trip more has been delivered, makes the takes as offline (`TGRecording`: round trip, punch range, one take per
pass of a loop, one undo step); a live Count In stays a timer before the sequencer and plays no part of the takes.
Should the device deliver nothing for a second meanwhile (its stream ended), the recording ends by itself, stops the
player and keeps the takes of what was delivered, still one undo step.
Live scenarios that record wire the Test Interface's output back to its input (`TestBackend.loopback`). Live, each pass
of a loop (a Training Mode pass too, at its own percentage) starts on the very sample the last one ends on: the
sequencer starts it inside the block (`MidiSequencer.loop`), with nothing silenced between the passes, and tells the
transport a span from that frame; the takes' live timeline starts each pass there, holding the pass that ended before
it (the takes and a monitored input sound late by plugin delay compensation, so that pass's end still sounds after
the jump) and always the next one, so the jump back crossfades as offline with nothing dropping out (a monitored
input going on across it does not even fade), and a live
recording's take of each pass starts on its first sample. Where the song stops, on any frame of a block, the sequencer tells the transport so from that frame (and "not playing" over the blocks after it while the output still sounds the end): the takes sound up to the very sample the song stopped on, late by plugin delay compensation as every track is, and nothing after it; a live recording follows only what plays. On the clock the sequencer stops after the block the output sounds the sequence's end in (its heard position has reached the last tick), so the player stops where the end of a song or a session is heard, not a block later. Live, a take played at another tempo than it was recorded
at is time-stretched ahead of the blocks by a worker of the takes, and a stretch once made is kept (`TGStretches`:
the last tap's, no more): a loop's passes at one speed are stretched once, a Training Mode pass at its new speed while
the pass before it plays, and nothing is stretched again at a jump back or when the same passage plays again at the
same speed; only the first stretch of a passage played at a new speed is made while its first blocks render. A jump live
playing did not foresee (I move the position while it plays) starts the takes again there with a hard cut instead of
a crossfade, for now. Live scenarios that play passes turn Play looped off during the last one, so the song ends where
it ends. The whole chain on this machine's real devices is an opt-in
test: `mvn test -Dtest=TestRealDevice -Dtg.audio.native=<TuxGuitar-audio-device's native-build/lib>` (skipped, saying
so, without it).
Interleaved click-up (`practice/interleaved_click_up`) is implemented but for the desktop's dialog and buttons: lib's
`app.tuxguitar.practice` works the steps out once (`TGClickUpLadder.of`: the settings checked once, refused saying why,
the ladder and its tail; `TGTempoScale`, a step's tempo as an exact fraction of the written one) and plays them as a
course (`TGClickUpLadder.course`, a `TGPracticeCourse`: a turn per step, in order, each its sections' measures at its
tempo scale for the passes set, no break, the last step the last turn; not timed; it takes any flag; its steps, which
`TGPracticeSteps` goes back over: Repeat step and Previous step move its cursor; its Count In clicks,
`TGPracticeCourse.clicks`, as long as the player's Count In whether on or not, `MidiPlayerCountDown.clicks`, as
interleaved practice's are), which `TGPractiseAction` plays
offline given the ladder (`ATTRIBUTE_CLICK_UP`) on the same timeline of turns as interleaved practice, and the player
live (`MidiPlayer.practise` of the course, started by editor-utils' `TGTransportClickUpAction`; Repeat step and
Previous step are `TGTransportStepAction`'s, `MidiPlayer.repeatStep` and `previousStep`, which lay the step chosen again
from its Count In as Play does after a pause), the Percentage of Tempo and Training Mode taking no part. Live, the takes
follow the steps as they follow interleaved practice's turns. A beat as the unit of both (`TGPracticeUnitKind.BEAT`,
`TGPracticeUnit.beat`: `TGPracticeGrouping.units` gives the beats of the measures of the pool or the passage) plays a
turn's span (lib's `TGPracticeSpan`: its beats, then the joint): offline and live a turn of the timeline plays what the
span plays of each of its measures, from one tick to another (`TGSongTime.unit`), and offline the notes of a span that is
not whole measures are its own, parsed alone (`TGMidiTaps`), so a note is cut at the joint and the joint plays only what
starts on its first tick. Units per block (`TGPracticeSettings.setUnitsPerBlock`, 1 until changed) makes a session's
pool blocks (`TGPracticeBlock`: `TGPracticeBlock.blocks` is the one place that cuts the pool's units into every run of
so many in a row, refusing fewer than 1 or more than the pool holds; a block weighs as its most difficult unit); the
chooser, the weight rule and the schedule take blocks, and a turn plays its block from its first unit to its last (the
plan's and the span's from and to, as a click-up step's run of sections), a block of beats through the barline to its
joint; `TGPracticeWording` words a block of more than one unit by its first and last unit, capitalised as a unit is
("Lines 4–5": `transport.practice.block-turn`, `block-timed-turn`, `block-break`, the run by
`transport.practice.block.<kind>`). The desktop sets it in Interleaved Practice's units per block field.
Live scenarios read a step played again exact, as any
other (the note under way when it was played again is over there, see Interleaved click-up). Planned: `plugins/nam_captures` (dropping a NAM capture on a track), the whole feature `@planned`. Open for it: how
TuxGuitar gives a capture to the real capture players (the old "Neural Amp Modeler"'s VST3 state holds the capture's
path, no public format; Gateway's and the TONE3000 plugin's are unknown), whether a song should carry the capture file itself so it opens on another computer, and whether a cabinet
impulse response (`.wav`) dropped the same way goes to the capture player's IR slot.

The conventions are those of `common/TuxGuitar-editor-utils/src/test/resources/features/README.md`: first person, in
the words of someone using TuxGuitar; behaviour, never the GUI; the action under test is the one `When`; earlier actions
are past-tense `Given`s; boundaries in Scenario Outlines; every `Then` fails if the feature does nothing.

| What | Where |
|---|---|
| Feature files | `src/test/resources/features/<area>/<name>.feature` (this folder) |
| Step definitions | `src/test/java/app/tuxguitar/audio/features/*Steps.java` |
| Scenario state | `AudioWorld`: the song of a document (for undo), the Test Interface, remembered takes |
| Runner | `TestFeatures` |

```
mvn -f common/TuxGuitar-audio/pom.xml test                                                   # implemented scenarios
mvn -f common/TuxGuitar-audio/pom.xml test -Dtest=TestFeatures -Dcucumber.filter.tags=@planned  # the whole spec
```

The second line fails on undefined steps until they exist; it proves every file parses and prints step snippets.

Before the file format changes, capture two golden files from today's writer: `saving/no-audio.tg` (the Background
song saved as a TuxGuitar file) and its `content.xml` as `saving/no-audio.content.xml`. Compare with the `TGVersion`
node masked, since that node holds the TuxGuitar release. A "reader of file format 2.0" is today's reader, kept as a
test fixture; give it the format code "tg", or it reports "Unsupported file format" instead of "please upgrade".

## Areas

| Area | Feature |
|---|---|
| `tracks/audio_tracks` | audio tracks: adding, channels, cloning, removing, which MIDI Port they need |
| `recording/recording_line_in` | arming, input channels and level, Count In, monitoring, recording at another Percentage of Tempo |
| `transport/the_click_accent` | the built-in click's accent on beat 1: the Metronome and Count In, time signatures, live and offline |
| `recording/takes` | takes, comping, punch-in, loop recording, repeats, undo, editing the song under takes |
| `plugins/hosting_vst3_plugins` | VST3 effects and instruments in a track's sound chain; what a scan reports, and why an editor does not open |
| `plugins/nam_captures` | dropping a NAM capture on a track (planned) |
| `plugins/default_instruments` | the default instrument of each kind of track (guitar, bass, drums, other) for a track without an instrument of its own |
| `plugins/nam_guitar_instrument` | Woodshed Guitar, the VST3 instrument TuxGuitar ships: plucked strings through a NAM capture, its profile; found in TuxGuitar's own plugins folder |
| `plugins/sound_chain_levels` | the Sound Chain panel's level meters: after each element, Track out (after Volume and Balance), Master; the clip lamps; measured only while the panel shows them |
| `plugins/track_panel_editor` | the Track panel's editor area after a song is opened: no editor (and no error message) for a track playing a MIDI instrument, the same plugin's editor shown again |
| `sync/keeping_audio_in_sync` | plugin delay compensation, latency, loops, Percentage of Tempo, tails |
| `sync/calibrating_the_recording_offset` | calibration: a recording offset per combination of audio devices, measured by clicks heard back on an input, or by playing along with them; when it can be trusted, using it, the offer at the first Record and in the Recording window (implemented: `TGCalibration`, one per context, measures on a thread of its own by `TGEchoRun` or `TGPlayAlongRun` (`TGCalibrationWay`, kept for the devices by `TGKeptCalibrationWays` once its offset is used), its clicks played by a `TGCalibrationPlayer` that takes over the live device's output, one per opening of it, and says what it found as a `TGCalibrationFinding`; `TGCalibrationRefusal` says why it cannot start, `TGCalibrationVeto` refuses what would play meanwhile; the offsets are kept by `TGRecordingOffsets`; `TGLiveAudio.needsCalibration` says when to offer it) |
| `saving/saving_audio_and_plugins` | saving and reopening; file format versions; other file formats |
| `export/exporting_audio` | exporting audio |
| `practice/interleaved_practice` | interleaved practice: measures, lines, pages or beats (each with its joint) in random turns, Count In per turn, difficulty flags, blocks of so many units in a row (implemented: choosing, flags, playing offline and live; the interval clock offline and live; beats with their joint offline and live; blocks, but for the desktop's field) |
| `practice/interleaved_click_up` | interleaved click-up: sections (measures, lines, pages or beats) added one at a time up a tempo ladder, a Count In at each step's tempo, passes, Repeat step and Previous step, live and offline, takes |
| `practice/adaptive_click_up` | adaptive click-up: with Adapt to my scores and "Record and score this session" on, a step played again until its passes make the score to go on, a slower try after so many misses, the gap in which the player waits for a step's score, what TuxGuitar shows (implemented: lib's settings, `TGClickUpSettings` adapting, bar and misses, refused by `TGClickUpLadder.of` while adapting; `TGClickUpLadder.course(clicks, recording)`, refused adapting when it records no track, gives `TGClickUpAdaptiveCourse`, a `TGPracticeAdapting` told each pass's result, `scored`, `unscored` or `overdue`, whose tries, `TGClickUpTry` on `TGPracticePlan.getTry`, `TGClickUpTries.after` decides; the label's try, slower try and "Scoring…", `TGPracticeWording.turn` of a `TGPracticeTurn` or `TGPracticeTurn.scoring`. Live, lib's `MidiPractice` holds the gap (see The gap) and editor-utils' `TGTransportClickUpAction` makes the course with the tracks the session start records, `ATTRIBUTE_RECORDING`, which this module's `TGSessionStart` sets; the session's recording tells the course each pass's result where the song is edited, `TGSessionRecording`, and its live timeline holds the gaps, `TGLiveTurns`. Offline, `TGPractiseAction` plays the tries one by one, each recorded and scored before the next is decided. Starting in the scenarios without sound makes the course with the tracks recorded, `ClickUp.start`; live, the player plays along each pass as it is laid, `AdaptiveClickUpLiveSteps`. Planned: the desktop's fields) |
| `practice/automatic_weights` | automatic weights: a measure weighed in interleaved practice by the average of its last scores, the bands, the scores averaged, a flag set by hand, the weight rule (implemented: lib's `TGPracticeSession.start(settings, song, scores)` and `app.tuxguitar.practice.history`, a session started by the app takes the averages from `TGPracticeJournal.averages(song)`, which reads the song's history and the digests of its tab as it is, `TGTabDigest`; the steps put scores in the history through the journal, or a scored take does) |
| `practice/practice_history` | the practice history: what a scored take and a practice session leave, what counts as practised, the song's id and where the history is found, Progress: the song map and the trend by day (implemented: lib's `TGPracticeJournal`, which a kept score (`TGKeepTakeScoresAction`), a session (`MidiPlayer.practise` live, `TGPractiseAction` offline) and a recording (`TGRecording`) add to and which keeps the song's history (`TGSongHistory`) in the log store `TGPracticeHistoryLog`, here in a temporary folder per scenario; `TGProgressIds`, `<progressId>` in the file, `TGPracticeHistory.days`; Progress is lib's `TGProgress`: its map `TGProgressMap`, a selection's trend `TGProgressTrend`) |
| `practice/session_takes` | recording and scoring takes during interleaved practice and click-up: only with "Record and score this session" on, Start setting up what recording lacks, a take per pass scored into the practice history against the tab track asked once at Start, the best take of each section kept aside when the session ends as one undo step, refusals at Start; live, the turn's and the rest's last score and the session's summary (implemented offline: `TGPractiseAction` with tracks to record, `TGSessionRecording.tracks`, asks `TGSessionRecording.refusal`, the note detector and the tab track, plays as recording does (`TGPlayAction.recording`), then `TGSessionRecording` records the passes into the session's takes, `TGSessionTakes`, through `TGRecording.session` (a `TGTakeKeeper` of the session's, not `TGTakeKeeper.SONG`; whole passes only), prepares each against the tab track (`TGTakeScoring.prepare` of a `TGTakePlacement`), scores it on `TGScoringQueue.submit(tasks, scored)` into the practice history and the session's takes, and once all are scored (`TGScoringQueue.afterScoring`) keeps `TGSessionTakes.best` by `TGKeepSessionTakesAction`, undoable by `TGUndoableSessionTakesController`; a take kept aside is lib's `TGTake.aside`, which `TGTakePlayback` plays only where chosen; a section is a `TGPracticeSpan`, equal by value, named by its turn's plan, `TGTimeline.planOf`; live: the start actions, `TGTransportPractiseAction` and `TGTransportClickUpAction`, are checked by `TGSessionStart` (refusal; then the note detector's download offered, the tab track asked, a track armed by `TGRecordStart.withATrack`, each when lacking, then the start run again), which records the session on the live device by `TGLiveSessionRecording`: it keeps the input, `TGKeptInput`, follows the session's timeline, `TGLiveTimeline.goesOn` telling a turn laid meanwhile from a new start, cuts each whole pass, `TGSessionPasses`, and hands it to `TGSessionRecording.recorded` where the song is edited (`TGScoringQueue.onSongThread`); the last score is lib's `TGPassScore` held by `TGPracticeUnderWay` and worded by `TGPracticeWording.turn(turn, last, messages)` and `rest`, the summary `TGSessionSummary`, shown by `TGScoringQueue.setSessionShown`; a take whose measure was removed is not kept, `TGSessionTake.keepIn`; the start check is installed by `TGLiveAudio.install`; the desktop maps the keep, words the Transport label and the rest overlay with the last score, laid by lib's `TGRestLayout`, and opens Score Results on the summary; UAT page `practice-session-takes`) |
| `scoring/scoring_takes` | scoring a take against a tab track (planned): turning it on, which tab track, verdicts, the score, presets, tuning, tab effects, scoring again, undo, saving |
| `scoring/listening_to_takes` | the list of an audio track's takes and listening to one, alone or with the song; using, deleting and scoring a take from the list (planned) |
| `scoring/note_detector` | the note detector: the offer, downloading, checking and installing it, loading it, what a download sends, and how well it hears a plucked string (`@detector`) |

## How the scenarios run

The module is a headless audio engine: sound chains, takes, and a render clock. Scenarios drive it offline, on the
sample clock of a fake audio device (`Test Interface`), in blocks of 512 samples, faster than real time. The device's
clock runs while TuxGuitar is stopped too.

Where playing and recording stop: "play the song from A" plays until the song ends; "for N passes" stops at the end of
pass N; "to B" or "until B" stops at B. All of them run on until the most delayed track has sounded everything before
the stop point, and a recording keeps taking input for one round trip after it, so what was played before the stop
point is in the take. That run-on is TuxGuitar's, not the step's: the step captures the output until TuxGuitar reports
it has stopped. "Stop at X" stops at once; "stop after X" stops at the first block after X sounds, but "stop after the
second Count In click" stops half a beat after that click's note reaches the drums, clear of its attack and of the third
click. "And do not stop it"
waits up to 10 seconds past the end of the song for TuxGuitar to stop on its own, and fails if it does not. A range
"from A to B" includes A and ends just before B. "I am recording from A" and "I am playing the song from A" mean that
recording or playing from A is under way when the `When` happens.

The test plugins are real VST3 bundles built for the tests, so scanning, loading in the helper process and the
plugin's own editor are exercised for real; their audio behaviour is fixed below, so every number can be checked
exactly. One integration test outside the features loads the VST3 SDK's `again` example. Their C++ source, and the
helper process's, is in `common/TuxGuitar-vst3/native`: before the tests of this module (and of `TuxGuitar-vst3`) Maven
runs its build (CMake, against the VST3 SDK pinned there) into `common/TuxGuitar-vst3/native-build`, once, and stops
saying what to install when no C++ toolchain is found. No binary is committed.

The module needs, besides `tuxguitar-lib`: `tuxguitar-editor-utils` (editing actions and undo), the synthesizer host
core and Gervill moved out of `desktop/TuxGuitar-synth` so they run headless, and at test scope `tuxguitar-midi` and
`tuxguitar-gtp` for the other-format scenarios. Sounding a note as it is entered is desktop code today
(`TGUpdateModifiedNoteController` calls `MidiPlayer.playBeat`); the module rebuilds that listener. Once implemented, the
module goes into the build-scripts POMs.

A past-tense `Given` checks that its action happened: "I have recorded from A to B" fails if the recording made no
take, so a scenario that then undoes it cannot pass when nothing was ever recorded.

## Changes to existing behaviour and code

These features change how TuxGuitar works today. They are requirements, not side effects:

- **A native audio backend** replaces Java Sound for the TuxGuitar Synthesizer. It opens the audio device chosen in
  TuxGuitar's settings at the device's sample rate, opens its input channels one by one, and reports the device's input
  and output latency. The audio between processors is 32-bit float, so a sound chain has room above full scale.
  The backend is `common/TuxGuitar-audio-device`, a JNI library over PortAudio (MIT-style licence) with ASIO, WASAPI,
  DirectSound and MME on Windows. The ASIO SDK is used under its GPLv3 option: builds with ASIO are distributed under
  GPLv3 (that module's README; a build configured without ASIO is not).
- **The sound chain is today's synthesizer program** (`TGProgram`: a MIDI receiver followed by audio processors,
  each enabled or disabled, moved up or down). VST3 effects and instruments are new processor types next to LV2's;
  LV2 entries appear in the readings and the numbering like VST3 ones. When the source is a General MIDI program it
  follows the channel's Bank and Program, and the sound chain reading names it from them. Today a custom program
  freezes Gervill's own `bank:program` and ignores Program changes; that stops, and a format 2.0 file whose program
  holds a different `bank:program` plays the channel's Program (the program's soundbank and channel mode are kept). The
  per-instrument presets in the synthesizer settings (`synth.program.<bank>.<program>`) are not changed by this
  feature: they apply where they apply today.
- **Plugins run apart from TuxGuitar, with no network port.** VST3 and LV2 plugins run in a helper process that talks to
  TuxGuitar over pipes or shared memory and never listens on a network port. For VST3 the helper's commands and replies
  go over the helper's own standard input and output (anonymous pipes: no name, so no other process can connect to
  them), and the audio stays in shared memory (a file both map); there is no named pipe, Unix socket or network port.
  Each VST3 plugin runs in a helper process of its own, so a plugin that crashes or hangs silences only itself; it is
  opened again, with its last state, the next time its sound chain opens.
  LV2 moves off its TCP socket
  (`TGRemoteHost`). Plugins load only from the VST3 (or LV2) folders. VST2 hosting was removed in 2024 because its
  bridge listened on a network port and was flagged as a Trojan (issue #312); the VST3 SDK is MIT-licensed since 3.8
  (October 2025), which fits TuxGuitar's LGPL-2.1.
- **Sample-accurate playback.** While the TuxGuitar Synthesizer plays, the audio device's sample clock drives the
  player, and every note reaches its instrument on its exact sample inside a block. The player reports a beat when the
  output sounds it (the plugin delay compensation and the output latency after the beat's events), so the played beat
  is no longer highlighted early by the output buffer. Live and offline the same
  synthesizer code times the events: before each block the sequencer sends the block's events, each on its frame (a
  note starts on that sample; Gervill starts its other events with the control period that holds it). Gervill's
  stream sounds what it renders two control periods later (600 samples at 44100 Hz): that is the latency of a sound
  chain with a General MIDI source, counted like a plugin's by plugin delay compensation and so by the round trip;
  offline each track's chain latency is taken out, so a note is heard from its sample. A MIDI Port other than the
  TuxGuitar Synthesizer keeps today's timing.
- **Seamless loops.** With Play looped on, the jump back to the start of the Loop Range is seamless: no restart, no gap,
  tails carry across. Count In sounds once, before the first pass, at the first pass's Percentage of Tempo.
- **Count In and Metronome** sound the built-in click on the TuxGuitar Synthesizer's own drums, outside every sound
  chain, whether or not the song has a percussion channel, on the sample clock, at the exact Percentage of Tempo (today's
  Count In rounds the tempo down to a whole bpm), and delayed like the tracks by plugin delay compensation. A Count In
  or Metronome click's position is the sample on which its note reaches the drums, where the built-in click starts:
  it adds no latency. No General MIDI sound is heard for them. The drums join the output at the
  Volume and Balance of the song's percussion channel, the channel they click on today, with the tracks' law; a song
  without one (today it has no Count In and no Metronome) clicks as a new channel sounds: Volume 127, Balance 64.
- **Default instruments by track kind.** A track whose sound chain has no instrument of its own (no chain, or a chain
  whose source is General MIDI, `gervill`) plays the default instrument of its kind, a VST3 instrument set once per
  computer (`TGDefaultInstruments`, in the `tuxguitar-audio` configuration: `audio.default-instrument.<kind>.class`,
  `.name`, and for guitar and bass Woodshed Guitar's `.profile`), found in the last scan by its class id. The kind is
  synth-core's `TGInstrumentKind.of(bank, program)`: the percussion bank is drums, General MIDI programs 24 to 31
  guitar, 32 to 39 bass, any other program other. One place decides it, live and offline alike: the synth channel
  asks the context's `TGDefaultSource` (audio's `TGDefaultInstrumentSource`, installed by `TGLiveAudio.install`) once
  it has a program (until then a chain's General MIDI source plays), and again when its kind changes; a chain's
  effects stay. The song keeps saying General MIDI (nothing in it changes); a kind without a default plays General
  MIDI, offline as live through the programs the synthesizer's settings keep (`TGSynthSettings`). A default the scan
  did not find (once there was a scan: `TGVst3Hosting.hasScanned`), or one that does not open (the channel's source is
  not open after its parameters: `TGDefaultSource.notOpened`), plays General MIDI too, never silence (an instrument the
  track chose itself that does not open stays silent, as before); the status line says so quietly
  (`TGStatusHint`, after a Record refusal, before the loading hint: `TGFallbackNotice`, messages
  `audio.default-instrument.not-installed`/`.not-loaded`/`.kind.*`), once per song opened or change of the defaults,
  for 5 seconds or until its cause no longer holds, and the log keeps the reason in English
  (`TGVst3PluginProcessor.getLoggedProblem`). A default that could not be loaded is remembered for the song
  (`TGFallbackNotice.hasFallenBack`): later Plays play General MIDI at once without trying it again, until the defaults
  change, the VST3 folders are scanned again (a scan's plugin list is a new object) or another song is played.
  Defaults are applied at once (`TGDefaultInstrumentSource.applyNow`): with the TuxGuitar Synthesizer as the MIDI Port,
  playing stops and the song's channels are sent their parameters again; the app does so once the VST3 scan it starts
  with is done (`TGLiveAudio.startPlugins`), and after the Sound Chain dialog's Scan again when nothing plays
  (`TGLiveAudio.scanAgain`, `TGDefaultInstrumentSource.applyWhenStopped`: while the song plays it plays on, and the
  next Play picks the defaults up). Settings > Sound offers the defaults only while the MIDI Port chosen on the page is
  the TuxGuitar Synthesizer, greyed with a line saying why otherwise (`TGDefaultInstrumentChoices.choosePort`). The Sound Chain dialog's source row says what a default source plays and
  why (`TGDefaultPlay`, from the same decision as `sourceFor`: `TGDefaultInstrumentSource.play`); "Keep in song"
  (`TGKeepDefaultInstrumentAction`, undoable) makes the default that plays the track's own instrument, its state taken
  from a helper once restored (`TGPluginStates.kept`), so Woodshed Guitar's profile is in the song. Edit on a default
  source opens the default instrument's own editor (`TGDefaultInstrumentSource.edited`, `TGOpenPluginEditorAction`):
  its state once restored is taken as the song's (`TGLivePlugins`), and the first change made there (a gesture, a
  profile loaded) keeps it in the song with that state, as Keep in song does (`ATTRIBUTE_STATE`), one undo step; the
  same plugin goes on as the song's source with its editor open (synth-core hands the default's processor over to the
  kept source, `TGSynthChannelProcessor.handOver`). Opening and closing it without a change keeps nothing, and what the
  plugin does once the default is another one (the settings changed) keeps nothing either. Undoing that keep hands the
  processor back to the default (synth-core hands it over whichever way the source changes between the default and the
  track's own of the same type), which then goes back to how its plugin opened and loads the profile the settings
  choose (`TGVst3Processor`); its editor stays open where it was, agreeing with the default as it was when it opened, so
  its next change keeps it again, and Redo leaves it open too (`TGLivePlugins`: an editor follows its plugin to the
  element it runs as; one never opened for the default closes). These scenarios keep the synthesizer's channels open
  and send them after each action, as the app does ("the TuxGuitar Synthesizer runs the song's sound chains").
  A default without an editor of its own (`Test Tone`) opens TuxGuitar's parameter editor instead
  (`TGLivePlugins.parameterEditor`, from the same decision as Edit: `TGDefaultInstrumentSource.edited(channel, effect)`);
  the first value set there that its plugin does not hold keeps the default in the song with that value, as one change
  (`TGSetPluginParameterAction`, `TGLivePlugins.keepDefault`: its state as when the editor opened, then the parameter),
  and the editor goes on as the source's; undone, it stays open on the default, as above.
  Woodshed Guitar is the guitar and bass default until another (or General
  MIDI, an empty class id) is set (`TGDefaultInstruments.WOODSHED_GUITAR`), playing the kind's profile: the one set
  for the kind, else the one TuxGuitar ships for it in `profiles` next to its own plugins folder (`RiffSmith Clean.nam`
  for guitar, `RiffSmith Bass Clean.nam` for bass: A2 captures of a clean amp and of a clean bass rig, amp and cabinet,
  by Matt Hartman, MIT, kept in `TuxGuitar-vst3/native/plugins/woodshed_guitar/profiles` and each pinned by SHA-256 in
  its CMakeLists). The element names
  it (`vst3.profile`, an element without a state of its own) and the processor has the plugin load it once
  (`Woodshed.load` with `host`: a load the host asked for, which the plugin does not tell as a change, so an editor open
  on the default keeps nothing when it loads again, after an Undo say, whatever became of the file), so Play waits while
  it loads as for a profile loaded in the editor; the song is not changed. A
  profile set whose file is not there plays the shipped profile instead (never the dry voice), the status line saying so
  (`audio.default-instrument.profile-missing`).
- **File format 3.0** for a song with an audio track. A reader of format 2.0 opening it as a `.tg` file refuses it with
  its "please upgrade" message (the step compares the message of the innermost cause). This version still opens format 2.0 files, and saves
  a song without audio tracks as format 2.0. A VST3 sound chain is saved under channel parameter keys outside the
  `synth.program` prefix, which older versions keep but do not use, so they play the General MIDI program. Which
  message an older version gives depends on the release: the released 2.1.x readers check the zip's entries before the
  version and refuse a 3.0 file with "Unsupported file format"; 2.0.x, and versions from this one on (whose format
  detector takes every major version from 2 up, and whose reader checks the version first), say "please upgrade".
- **Audio export** gets sample rate and bit depth options (16 bits, 24 bits, 32-bit float) next to its File Type
  (as today: WAVE, AIFF, AU) and File Encoding; 32-bit float is the PCM_FLOAT encoding it offers today. Takes recorded at
  another sample rate are resampled. Exporting always renders through the TuxGuitar Synthesizer, whatever the MIDI
  Port. The file runs on for the longest tail of an effect or a VST3 instrument that is heard; tails of muted or
  left-out tracks and of disabled effects do not count. Along one sound chain the tails add up (an echo of an echo rings
  for both); an endless tail counts as 10 seconds.

## Rules every feature relies on

- **The TuxGuitar Synthesizer**: while playing and recording, sound chains, audio tracks and VST3 plugins work only
  when the MIDI Port is "TuxGuitar Synthesizer"; any other MIDI Port bypasses them. Exporting audio always renders
  through the TuxGuitar Synthesizer.
- **Takes are shared, never copied**: a take's samples never change once recorded. Cloning, pasting and undo snapshots
  share them, so undo does not multiply memory.
- **The song and the session**: arming, monitoring, input level, the punch range, the audio device and the recording
  offset are not part of the song. A track's monitoring is `Off` until I set it, and is kept while the track is
  disarmed and armed again. They are not saved, not undoable, and do not mark the song modified. Each audio
  track's input channel(s) and each track's next take number are part of the song.
- **During a recording** the song cannot be edited (moving a track and copying a song in included) and Play Mode, the
  punch range, arming and input channels cannot be changed; such actions are refused. Mute, solo, a channel's Volume and
  Balance, monitoring and gestures in a plugin's editor still work; they change what is heard, never what is recorded. An undo step made during a recording comes before the recording's.
- **Recording stops at the end of the song**: to keep the ring of a last chord, add an empty measure.

## Glossary

### Time and positions

- **Sample**: one frame of audio at the audio device's sample rate. At 44100 Hz and 120 bpm a quarter note is 22050
  samples and a 4/4 measure 88200; at 48000 Hz they are 24000 and 96000.
- **Position**: `measure <m> beat <b>`, both from 1. A beat is the unit of the measure's time signature (an eighth in
  6/8, so 6/8 has 6 beats); `beat 2.5` is half way through beat 2. "The end of measure 4" is where measure 5 would
  start. Short form in readings: `m2b1`, `m2b2.5`.
- **Editing tempo and time signature**: "the tempo from measure 3 to the end" changes measures 3 to the last; "the time
  signature of measure 2 only" changes measure 2 alone.
- **Song time**: positions as the song plays them, following repeats and alternate endings. A **pass** is one time
  through a repeated or looped range. "Until the song ends" follows song time; "to the end of measure 4" is a position.
- **Percentage of Tempo, Play looped, Loop Range, Training Mode, Count In, Count In ticks, Metronome**: the existing
  Play Mode and transport settings. Training Mode raises the percentage after each pass of the Loop Range, from its
  start percentage to its end, by its increment. Count In starts playing: its first click is where the output starts.
- **Click**: what Count In and the Metronome play, a TuxGuitar setting (not saved in the song, not undoable): beat 1's
  sound (the other beats' sound played accented, until I choose another), the other beats' sound (the code-made Click,
  a built-in recording, or a WAV file of my own) and the click volume in dB (-30 to +12, 0 dB being the loudest a
  General MIDI velocity gives): the code-made Click, beat 1 accented, at -3 dB until I change it. On the TuxGuitar
  Synthesizer the drums play the sounds at the volume; another MIDI Port plays each sound's drum note at the volume's
  velocity (127 x 10^(dB/20), at most 127), beat 1 accented 3 dB louder.
- **The built-in click**: the sound of Count In and the Metronome on the TuxGuitar Synthesizer, made in code (no
  recorded sample, no General MIDI): a 1500 Hz sine from phase 0, its level rising in a straight line over its first
  0.2 ms, then falling by a factor of e every 5 ms, silent 30 ms after it starts. It is the same on the left and the
  right, and its level is 0.5 times the click volume's gain, 10^(dB/20) (its peak, 0.9 of that, is -9.9 dBFS at the
  default -3 dB). Beat 1 of each measure is **accented**: a 2000 Hz sine, 3 dB louder (its level 0.5 x 10^(3/20), about
  0.71, times the volume's gain), with the same rise and fall; a recording accented is played 2 semitones higher and
  3 dB louder; the Metronome accents each measure's first beat as its time
  signature says (a Metronome started mid-measure does not accent the beat it starts on), and Count In the first click
  of each measure it counts, in the time signature of the measure it leads into (8 ticks in 4/4: clicks 1 and 5; 6
  ticks in 3/4: clicks 1 and 4). It starts on the sample its note reaches it, at every sample rate the same sound, and
  adds no latency.

### Tracks and sound

- **Audio track**: a track that sounds its takes instead of notes. It has no strings, holds no notes, and has a channel
  of its own that no other track shares and that does not use one of the 16 MIDI channels. It records from the input
  channel(s) set for it.
- **Sound chain**: what a track sounds through: a source followed by audio processors (VST3 or LV2 effects), in
  processing order. It belongs to the track's channel; tracks sharing a channel are summed into one chain.
  **Sound chain reading**: the source and the effects joined by ` > `, a disabled effect in brackets:
  `"Distortion Electric Guitar > Test Gain > [Test Clip 0.5]"`.
- **Source**: a General MIDI program played by the TuxGuitar Synthesizer (read by its name, e.g.
  `Distortion Electric Guitar`), a VST3 instrument (read by its plugin name), or, on an audio track, its takes (read
  `takes`).
- **VST3 effect**: a VST3 plugin that processes audio (an amp modeler, a pedal). Always "VST3 effect", never a bare
  "effect": TuxGuitar's "Effects" are note effects. "VST3 effect 2 of track 1" is the second effect in track 1's sound
  chain. A mono signal into an effect with a stereo input feeds both its inputs; a stereo signal into an effect with a
  mono input is fed as the mean of its two sides.
- **VST3 instrument**: a VST3 plugin that turns notes into sound; it replaces the General MIDI program as the source.
  Notes reach it with their velocity, and bends reach it per note, in exact semitones, so other notes ringing on the
  track are not bent.
- **Woodshed Guitar**: the VST3 instrument TuxGuitar ships (in **TuxGuitar's own plugins folder**, `vst3` next to the
  folder of its native libraries, `lib`, in the install directory, scanned after the system's VST3 folders). Each note
  plucks a string of its own (one voice per note id); the strings are summed and played through its **profile**, the
  NAM capture loaded into it, the same signal left and right. Its **dry voice** is what it sounds with no profile.
  "Woodshed Guitar of track 1" is the plugin of track 1's source.
- **Kind** (of a track): guitar, bass, drums or other, from the track's General MIDI instrument: a percussion channel is
  drums, the General MIDI Guitar programs (24 to 31) guitar, the Bass programs (32 to 39) bass, any other program other
  (`TGInstrumentKind`). Strings and tuning play no part.
- **Default instrument**: the VST3 instrument a track of a kind plays when its sound chain has no instrument of its own
  (no chain, or a General MIDI source), a setting of the computer, not of the song. Woodshed Guitar for guitar and bass
  until another is set; none (General MIDI) for drums and other until one is set.
- **Profile** (of a default Woodshed Guitar): the NAM capture it plays for guitar or bass tracks, set per kind in the
  settings, each kind its own; the **shipped profile** of the kind (RiffSmith Clean for guitar, RiffSmith Bass Clean for
  bass) when none is set or the file set is not there.
- **Fallback**: a default instrument not installed or not loaded plays General MIDI instead; the status line says so
  quietly.
- **NAM capture**: a `.nam` file, a Neural Amp Modeler model of an amp or pedal, in the A1 format (JSON) that
  NeuralAmpModelerCore reads; "a NAM capture that multiplies the signal by 3.0" is one of the architecture `Linear` whose
  single weight is 3.0, made at 44100 Hz unless the scenario gives a rate. A capture **made at** a sample rate is played
  at that rate: Woodshed Guitar resamples into it and back, and reports the delay that adds as its latency.
- **Loudness** (of a NAM capture): how loud it plays a standard input, in dB, as NAM's trainer measures it and stores it
  in the file's metadata (`"loudness"`). Woodshed Guitar **evens out** a capture that stores it to -18 dB (NAM's own
  plugin's target in its Normalized output mode), before Output level; one that stores none plays at its own level.
  "Its loudness -24.0 dB" is a capture whose metadata stores that.
- **A1 and A2** (NAM captures): the two NAM model families. Woodshed Guitar plays every capture NeuralAmpModelerCore
  v0.6.0 reads, file versions 0.5.0 to 0.7.x: A1, WaveNet (Standard, Lite, Feather, Nano), LSTM and ConvNet; A2, the A2
  WaveNets (Full and Lite) in their slimmable container (Quality chooses); and `Linear` (an impulse response). A newer
  file version, or an architecture the core does not know, is refused, saying what the core's validation says.
  **The test captures** (`src/test/resources/captures`): "A1 standard test.nam" and "A2 test.nam", made by
  `make_test_captures.py` from the structure of NeuralAmpModelerCore's own examples with weights of their own
  (deterministic), so no real capture is in the tests.
- **Volume and Balance**: the channel's, applied after the sound chain, with today's laws. Balance 0 is full left, 127
  full right, 64 the centre (today's constant-power law leaves the two sides up to 1.3% apart there). Volume 127 with
  Balance 0 or 127 passes the signal unchanged to its side. On a stereo signal the same law applies to each side: the
  left side is scaled as a mono signal's left, the right as its right.

### Recording

- **Audio device**: the audio interface TuxGuitar plays and records through, chosen in TuxGuitar's settings.
- **Input channel**: one input of the audio device. A take recorded from one input channel is mono; from a pair,
  stereo. Two audio tracks may record the same input channel.
- **Arm**: mark an audio track to record from its input channel(s). Only audio tracks can be armed.
- **Take**: one recording on an audio track over a stretch of song time with no jump in it: the dry input (effects are
  never recorded into it), stored as 32-bit float at the audio device's sample rate, anchored measure by measure: each
  measure's audio sits at its offset from the measure's start in quarter-note time (a measure changed from 4/4 to 8/8
  keeps its audio where it was; audio past the end of a shortened measure is not heard, and comes back only by undo).
  When the tempo the song sounds at (its tempo × Percentage of Tempo) differs from the one the take was recorded at, the
  take is time-stretched so its beats stay on the song's beats; at the same tempo it plays its samples unchanged. A recording that crosses a repeat, an
  alternate ending or the jump back of a loop makes one take per stretch. Takes get numbers in recording order from the
  track's next take number, which undo restores and deleting a take never lowers.
- **Takes reading**: a track's takes, newest first, as `take <n>: <from> to <to>` joined by `, `:
  `"take 2: m2b1 to m4b1, take 1: m1b1 to m3b1"`.
- **What a track plays**: at each point, the newest take covering it, unless I have chosen a take for those measures
  (comping): the take I chose last for a measure plays there. Choosing a take for measures applies to the measures it
  covers, and is refused if it covers none of them. A new recording plays where it recorded: it clears the choices
  there. A cloned track keeps its takes, its choices and its next take number.
- **Editing measures under takes**: takes follow their measures like notes. A measure inserted inside takes is silent
  for all of them, and a take spans over it. Removing a measure removes its audio. Pasting a measure pastes the audio
  that plays there as one new take sharing the samples (even when two takes play in it); pasting a measure that plays
  nothing leaves the target's audio as it was. Audio cannot be pasted onto a guitar track, nor notes onto an audio
  track.
- **Playback reading**: which take a track plays, measure by measure: `"m1: take 1, m2: take 2, m3: take 2, m4: none"`.
  A measure where the take changes inside it is split by beat: `"m2b1: take 1, m2b3: take 2"`.
- **Crossfade**: where a track goes from one take to another, the fade lies on the newer take's side of the boundary
  (a take chosen for a measure counts as the newer there; between takes chosen for neighbouring measures, the newer is
  the one recorded later): going to a newer take, it fades in over its first 256 samples while the older fades out;
  going back to an older take, the newer fades out over its last 256 samples before the boundary while the older fades
  in. Where a take starts or ends against silence there is no fade, except between two chosen takes: there the newer
  one fades on its side even where the older has no audio under the fade (it just fades in, or out). At a jump in song
  time (a loop's jump back, a repeat, an alternate ending), and where a take's audio is cut inside it (a removed
  measure, an inserted one, a shortened measure), the audio before fades out over its last 256 samples and the audio
  after starts at full level; only the monitored input never fades there when it goes on after the jump (the input
  itself never jumps). At a punch range boundary, the monitored input counts as the newer take.
- **Punch range**: measures outside which a recording keeps nothing. It stays on measure numbers and ends with the
  song; one that starts past the end of the song is refused, and removing all its measures removes it.
- **Loop recording**: recording with Play looped on: each pass over the Loop Range records a take. One recording is
  one undo step, however many takes it makes.
- **Monitoring**: hearing an armed track's input through its sound chain. Each audio track's monitoring is `Off`,
  `Auto` or `Always`; it only matters while the track is armed. `Auto`: the input is heard while stopped, and while
  recording inside the punch range (or everywhere, without one); while just playing, the track plays its takes.
  `Always`: the input is heard whenever the track is armed, and the track's takes are not, so I can practise along with
  the song without recording. `Off`: the input is never heard. Whatever the monitoring, while recording the armed
  track's takes are silent where it records (inside the punch range, or everywhere without one).
- **Input level**: the peak of what a track's input channel(s) delivered over about the last two thirds of a second
  (the newest 56 blocks of 512 frames), in dBFS (the higher of the two for a pair). At -0.1 dBFS or above the input is
  **clipping**; it shows **has clipped** until I reset it. An armed track's input level follows its input whenever the
  audio device runs: stopped, playing and recording.
- **Round trip**: output latency + the plugin delay compensation of what I hear + input latency + recording offset.
  A take is placed earlier by its round trip, so one recorded against General MIDI tracks lands on the beat although
  Gervill sounds them 600 samples late (at 44100 Hz). The Count In and the Metronome add nothing to it.
- **Latency**: how many samples late something delivers its sound: a plugin, the audio input or the audio output.
- **Recording offset**: a setting, in samples, added to the input latency the audio device reports, because drivers
  sometimes report it wrong. Calibration gives each combination of host API, input and output device its own.
- **Calibration**: measuring the recording offset: clicks played through the audio device are heard back on an
  input, and the offset is how much longer they took than the latencies the device reports; or, when only the guitar reaches the input, the player hits the
  strings on each click, and it is how much later the hits arrive. The offset set before plays
  no part in it.

### Sync

- **Plugin delay compensation**: delaying each track, the Count In and the Metronome so that all reach the output as
  late as the slowest track: the slowest sound chain's latency, Gervill's included, a muted track's too. The Count In
  and the Metronome (the built-in click) delay nothing, so without a General MIDI track or a delaying plugin there is
  none. A monitored input is not delayed by it. When a plugin's latency changes while playing, the
  tracks are together again from the next beat (TuxGuitar realigns them at the next block it renders). Playing to the end of the song runs on until the most delayed track has
  sounded its last beat.
- **Time-stretch**: playing a take faster or slower without changing its pitch.
- **Tail**: what an effect still sounds after its input stops, as long as it reports (an echo, a reverb). Tails carry
  across the jump back of a loop and across repeats, and are cleared when playback stops or I start it elsewhere. An
  exported file runs on for the longest tail, at most 10 seconds.

### Measuring

- **A track's tap**: the audio of the track's channel where it joins the output mix: after its sound chain and plugin
  delay compensation, before Volume and Balance. "Track 2 sounds ..." is measured at track 2's tap.
- **The output**: what the audio device plays, left and right: every channel after Volume and Balance, the Count In and
  the Metronome.
- **The drum tap**: the TuxGuitar Synthesizer's own drums, where Count In and the Metronome click, where they join the
  mix. Count In and Metronome clicks are counted there, in two parts: a click's position is the sample on which
  TuxGuitar sends its note to the drums, where the built-in click starts (its attack is no one-sample click, so the
  position is not measured from the audio), and each click must sound on the drum tap, and in the output, above -60 dBFS
  within its beat. **The Count In (or Metronome) clicks sound the built-in click at V dB, accented on ...**: from
  the first click to the end of the last, the drum tap is, sample for sample, the plain built-in click at that volume
  from each plain click's sample, silent between the clicks; an accented one is measured, its frequency over its first
  20 ms (2000 Hz within 1%) and its level (root mean square over its 30 ms) 3 dB above the plain click's within 1%.
  Live, the output's clicks are measured the same way, against the plain click on beat 2.
- **A track plays for N seconds**: how long its audio lasts as the song plays; **a take is N samples long**: how long it
  is stored.
- **Click** (in a take or a signal): a one-sample impulse. Its position is its first sample above half its peak; next to a tone, a click is a
  jump of more than 0.1 between two samples. A time-stretched click is no longer one sample.
- **Peak**: the largest absolute sample value, 1.0 being full scale (0 dBFS).
- **A note within 1%** (of a plucked string, rich in overtones): the frequency of the highest level, from 20 Hz to
  2 kHz, over the measure's sounding samples, is within 1% of the note's pitch.
- **Track 1 sounds N times what track 2 sounds, sample for sample within e**: on both sides of the taps, every sample of
  track 1 is within e of N times track 2's at the same sample.
- **Track 1 sounds N times what track 2 sounds, in time to the sample, within p% RMS**: of the lags up to 64 samples
  either way, track 1 fits N times track 2 best (least root mean square of what is left) at 0, and what is left there is
  within p% of N times track 2's root mean square (left side).
- **A tone within 1% (or 1 Hz)**: by its fundamental frequency. **No ... above -60 dBFS**: by the level at that
  frequency. **Nothing**, in a list of tones per measure: no tone above -60 dBFS there.
- **Nothing else above -60 dBFS**: no sample other than the named signals above 0.001.
- **Musical position**: quarter notes from the start of the song, in song order as written (measure 2 beat 1 of a
  4/4 song is quarter-note position 4).
- **TuxGuitar reports a beat**: the beat the player shows as played (the played-beat highlight). **Within 1 sample of
  the output sounding it**: the first sample of the clock at which the reported position reaches the beat's tick is
  within 1 of where the output sounds the beat (where its note starts, the render's latency and the output latency
  later); in a turn it is looked for from where the output sounds the turn's first measure.
- **A note of Test Sine** (the practice Background puts MIDI note 35 plus the measure's number on every beat of track
  1): a beat's note is the MIDI note nearest the tone the track's tap sounds over the beat (its fundamental, clear of the
  beat's first and last 64 samples), when within 1% of it; it starts where a sine at that note's pitch from phase 0 (as
  Test Sine starts each note) fits the beat's 2048 samples after its first 64 best, scaled to them by least squares,
  searching 8 samples around the beat; it fits when what is left is under 1% of the sine's peak (root mean square).
  The echo of a note (Test Echo) is found the same way, at the note's pitch, after the note ends.
- **A turn** (heard): its first measure is where its first note starts, its end where its last note ends (that note's
  start and a beat); its Count In is the clicks from the end of the turn before (or the start) to its first measure.
- **A beat at P%**: where the beat falls when the song plays at P% Percentage of Tempo.

## Test plugins and devices

"The VST3 folders hold the test plugins" installs all of these:

| Plugin | Kind | Does | Latency | Tail |
|---|---|---|---|---|
| `Test Gain` | VST3 effect | multiplies the signal by its parameter `Gain` (2.0 by default) | 0 | 0 |
| `Test Clip 0.5` | VST3 effect | clips the signal to plus or minus its parameter `Ceiling` (0.5 by default); no editor of its own | 0 | 0 |
| `Test Latency` | VST3 effect | delays the signal by its parameter `Latency` in samples (0 by default) | `Latency` | 0 |
| `Test Echo` | VST3 effect | adds one copy of the signal at half its level, 0.3 s later (13230 samples at 44100 Hz) | 0 | 0.3 s |
| `Test Drone` | VST3 effect | passes the signal and adds a 100 Hz tone at 0.1 forever | 0 | infinite |
| `Test Hang` | VST3 effect | passes the signal, and hangs once: the block holding the sample its parameter `Hang at` counts to (samples processed since it started; never by default) comes back `Hang for` milliseconds later (never by default) | 0 | 0 |
| `Test Stereo` | VST3 effect | mono in, stereo out: the signal on the left, half of it on the right | 0 | 0 |
| `Test Tempo` | VST3 effect | passes the signal and records the tempo, time signature, play state and musical position it is given | 0 | 0 |
| `Test Sine` | VST3 instrument | a sine at each note's pitch, peaking at 0.5 × velocity / 127, following per-note tuning | 0 | 0 |
| `Test Click` | VST3 instrument | a click of +0.5 at the start of each note, delayed by its parameter `Latency` (0 by default) | `Latency` | 0 |
| `Test Tone` | VST3 instrument | `Test Sine`'s tones at its parameter `Level` (1.0 by default); no editor of its own | 0 | 0 |
| `Test Capture` (planned) | VST3 effect | a capture player: multiplies the signal by the gain its NAM capture holds (1.0 with none), and reports the capture it plays; the capture's path is in its state | 0 | 0 |

Each test plugin keeps a state of 1 KB that changes with its parameters and its preset, so saving can be checked byte
for byte, and has its own editor (except `Test Clip 0.5` and `Test Tone`) with presets; `Test Gain`'s preset `Loud` sets `Gain` to 4.0. "The plugin sets X to v" is the plugin doing
it from its own editor, as one gesture (begin edit, changes, end edit). "Track N's plugin loading "X" as Play starts" is
the plugin, as Play starts, telling its host it restores its state in the background (`IProgress`,
`AsyncStateRestoration`, its description X; none without), as a plugin loading a file on a thread of its own does, until
the scenario says it has finished. The helper process reports its process id and
open sockets, so "runs apart" and "listens on no network port" can be checked.

TuxGuitar's own plugins (built by the same native build, into `native-build/plugins`, apart from the test plugins;
"the VST3 folders hold the test plugins and TuxGuitar's own plugins" adds that folder):

| Plugin | Kind | Does | Latency | Tail |
|---|---|---|---|---|
| `Woodshed Guitar` | VST3 instrument | plucks a string per note, peaking at 0.5 × velocity / 127, following per-note tuning and damped at its note off; the strings summed, scaled by its parameter `Input gain` (dB, 0 by default), played through its profile (evened out to -18 dB when the capture stores its loudness, as NAM's own plugin does in its Normalized output mode; at its own level when it stores none), then scaled by `Output level` (dB, 0 by default); the same on both sides. Loads a profile from a path given in a message (as its editor's Load profile... does) and says it is dirty, or refuses the file saying why (what NeuralAmpModelerCore's validation says of a .nam it cannot read). A profile is loaded in the background: a thread of the plugin's own reads and checks the capture (a file, or a state's contents given back) and makes its model ready for the host's rate, so its helper goes on answering and playing; the profile it had plays on (its editor says "Loading <file>..." meanwhile), then the new one is handed to the audio thread through an atomic pointer (no lock, no allocation there) and takes over at the next block, crossfading linearly over 30 ms while the plugin sounds (its last block did; at once after a silent one); its latency is reported from that hand-over, so plugin delay compensation realigns from the next block. A render that is not live (an export, the scenarios that do not play live: the helper tells the block's process mode, protocol 6) waits for a profile being loaded, so it plays from the next block; while a profile loads it tells its host it restores its state (`IProgress`, `AsyncStateRestoration`), so live, Play waits for it (5 seconds at most, then plays its dry voice until the profile is ready); parameter `Quality` (0: Full, by default; 1: Light) chooses the light model of a slimmable capture (A2); its state holds the profile's path and contents (in TuxGuitar the contents are kept apart, stored once per song; a state that holds them, as other programs and the commits before this were given, is read too), and a state given back plays those contents whatever became of the file since (a song sounds the same each time it opens). When the file at the profile's path is there and holds other bytes, it says "The profile file has changed since it was loaded." (checked when a state is given back, a file is loaded and its editor opens), and its editor offers Update from file, which loads that file as Load profile... does. Its editor (Windows) has Load profile..., the profile's and the refusal's lines, that notice with Update from file, and a control per parameter, each move a gesture (TuxGuitar's parameter window is only for plugins without an editor); messages read what it shows and move a control as the user does. Its texts (the editor's and its reasons) come from a string table of its own (`text.h`: TuxGuitar's translation files are out of a plugin's reach), keyed so a language can be added beside English, chosen by the system's UI language (`GetUserDefaultUILanguage`), English for a language or a text it lacks; only English ships, so the scenarios read English. Its parameter names and units stay English (a host names them; TuxGuitar's parameter window is not shown for it on Windows). How it chooses is checked by its own program, `woodshed-guitar-text-test` (TuxGuitar-vst3's `TestWoodshedChecks`, which also runs `woodshed-guitar-level-test`, the check of how loud it plays a capture) | 0, or the resampling's delay for a profile made at another rate | 0 |

`Old Amp` is a VST 2 plugin placed in the VST3 folders by a scenario. `Missing Amp` is no plugin at all: a scenario's
song names it by a module that is not on this computer (as a song made where it is installed would). The NAM captures
a scenario places in the VST3 folders (`.nam`, loose or in a folder named like a bundle, `NamModels.vst3`) hold
nothing a scan reads. `Test MIDI Out` is a MIDI Port other than the TuxGuitar Synthesizer.

`Test Interface` (and `Other Interface`) are audio devices with the sample rate and input channels a scenario gives
them (44100 Hz and 2 by default). Each delivers the input late by its input latency and sounds the output late by its
output latency (0 by default), and reports those latencies unless a scenario says it reports something else.

Signals: "the player plays ..." is what reaches the input: the scenario's musician (not TuxGuitar's player), playing
in time with what they hear at the output. "Track N has a take of ..." puts a take on the track directly, as if
recorded at the song's tempo. A signal is `clicks of -0.25 on every beat`, `one click of -0.25 at <position>`,
`a <f> Hz tone peaking at <p>` (a sine; `<p>` may be in dBFS; 0.4 when not given), `a tone per measure of <f1>, <f2>,
... Hz` (a different tone in each measure from the take's first, one per measure it covers, so a shift by whole beats
shows), or `a constant level of <v>`. `<signal> for <duration>, then <signal>` plays one after the other;
`<signal> on the first pass and <signal> on the second` changes with the pass. "Track N sounds 220, 330 and 440 Hz in
measures 1 to 3" means each measure sounds its tone, within 1%, and no other above -60 dBFS.

### Practice

- **Interleaved practice**: a session of a number of **turns**. Each turn plays one **block** (one **unit**, until I
  change Units per block) chosen from the **pool**, each of its measures once and in score order (repeat signs and
  alternate endings inside it are not followed; a measure no pass of the song reaches, such as a third ending of a
  repeat played twice, plays too), with a
  Count In before it: interleaved practice's own **"Count In before each turn"**, on until I turn it off, whether or not
  Count In is on, in the time signature and tempo of the unit's first measure at the session's tempo (Count In
  ticks set its length as usual). The next turn's Count In (or, with "Count In before each turn" off, its first
  measure) starts at the end of the turn before, with no gap; after the last turn the player stops by
  itself. A turn's end is a jump in song time: takes fade out before it and start at full level after it (see
  Crossfade), live as offline, and effect tails ring on into the next turn as across a loop's jump back. The Metronome
  clicks on the turns' beats as usual. Stop, moving the position, or an edit to the song ends the session, except
  flagging a measure (see Difficulty flag), muting or soloing a track, adding, changing or removing a marker, and
  changing a plugin's settings (a profile loaded or a control moved in its own editor, an effect bypassed; the song
  keeps its state) (each still an undo step; their undo and redo keep the session too). Adding, removing or moving an
  effect, or choosing another instrument, ends it. The caret moves freely during a session,
  playing or paused: clicking the score or moving the caret, a measure at a time too (Measure First, Previous, Next
  and Last, from the menu, the toolbar or the Transport window), moves only the caret, not the position, so the
  session goes on (and the Difficulty flag goes to the caret's measure); moving the position (the transport) still
  ends it. Selecting stays refused. Record is greyed out and refused during a session (a key bound to
  it runs it; with "Record and score this session" on the session records its passes itself, see Session takes), quietly: the status line says why for a few seconds ("Interleaved practice is under way: stop it to
  record."), no error message. During a session, playing or paused,
  every menu item and toolbar button of an edit the session refuses is greyed out. Pause keeps the session: Play then plays the paused turn again from the start of its Count In,
  and the session goes on from there with the turns it had chosen; the turns before it count as played. A session
  needs a sequencer that takes the turns added while it plays (TuxGuitar's own); on another it is refused, saying why. Play looped, the Loop Range, the Percentage of Tempo and Training Mode take no part in a
  session, and they are as they were afterwards. It plays at **its own tempo**, given in percent of the written tempo
  (100% until I change it) or in bpm: in bpm each turn's first measure plays at that bpm, whatever its written tempo,
  and a tempo change inside the turn keeps its proportion (a measure written at half the first one's tempo plays at
  half that bpm). A tempo below 1 is refused ("The tempo is below 1%.", "The tempo is below 1 bpm."). Every track plays, with its mute and solo as usual. **The output holds N turns started**: N
  turns whose Count In or first measure began. "Turn 2" counts from 1, in the order played.
- **Interval clock** (off until I turn it on): times the session instead of counting its turns. Each turn **loops**
  its unit: it plays it **pass** after pass, back to back, with the Count In before its first pass only ("Count In
  before every loop", off until I turn it on, puts one before each pass; with "Count In before each turn" off there is
  none to put; the dialog shows it right under "Count In before each turn"). A pass
  starts only before the **turn's time** (whole minutes, 3 until I change it) is up, counted from the turn's start (its
  first Count In click, or with "Count In before each turn" off its first measure), and then plays to its end, its
  Count In included; so
  a turn lasts its time or a little more. A pass lasts as long as its measures take at their own tempos, at the
  turn's tempo, so how many passes a turn plays is known when it starts. A **break** of silence (whole seconds,
  30 until I change it; 0: none) follows every turn but the last: nothing sounds in it but what rings on, such as an
  effect's tail. The break is the start of the next turn: that turn is chosen when the break starts, and all through
  it TuxGuitar shows the turn's first measure and reports its unit and the time left in the break, so a flag set
  during the break counts from the cycle after the one that turn opens. The **session's time** (whole minutes, at
  least a turn's, 30 until I change it) decides the last turn: when a turn starts, another follows only if this turn's
  end plus a break comes before the session's time is up, counted from the first turn's start as the turns and breaks
  are planned (a pause, and what Play plays again after it, do not count). So the session ends at a turn's end, never
  in a break, and may run past its time by part of a turn. The time left that TuxGuitar reports is rounded up to the
  second and counts to the turn's end, the pass under way included. A pass's end is a jump in song time, as a turn's
  end is (takes fade, tails ring on). With No consecutive repeats on, the weight rule counts the most turns the
  session can hold: its time over a turn's time plus a break, rounded up; a pool of one unit is not held to the rule
  and plays it every turn. Pause during a turn: Play plays the paused pass again from a Count In (with "Count In
  before each turn" on, even when the pass had none of its own), then the turn's passes left; pause during a break: Play starts the next
  turn's Count In at once. Stop, moving the position or an edit ends a session in a break as in a turn. Without the
  interval clock a turn plays its unit once (see Plays per turn) and the session plays the number of turns set.
- **Plays per turn** (1 until I change it; below 1 is refused, "A turn plays its block at least once."): without the
  interval clock, how many times a turn plays its block, pass after pass, back to back, before the next turn chooses
  another; the Count In before its first pass only, unless "Count In before every loop" is on (the dialog lets it be
  turned on when the plays are more than 1, or with the interval clock). A turn is its plays together: the number of
  turns, the weights, the cycles and No consecutive repeats count turns, not plays, so 10 turns of 3 plays sound 30
  passes. TuxGuitar reports the turn and which of its plays sounds ("Turn 4 of 10: Line 3 (play 2 of 3)"). With the
  interval clock on, plays per turn take no part (the dialog greys them out): the turn's time decides its passes.
- **Unit**: a **measure**, a **line**, a **page**, a **beat** (see A beat) or a **section** (see Section). A line is a fixed group of measures and a page a fixed group of
  lines, counted from measure 1, set for the session ("lines of 4 measures and pages of 4 lines", 4 and 4 until I
  change them); the last line or page holds what is left. They do not follow the score's layout (on screen, lines
  reflow with the window and the zoom, and the Page layout has no pages).
- **Section** (a marked section): a unit as long as it is written, for a song that is a collection of licks, each
  under its own marker. A section runs from a marker's measure to the measure before the next marker, the last one to
  the song's end; measures before the first marker are in no section. Sections are numbered from 1 in score order and
  named by their marker's title (a marker without one: by its measure, `#3`). They are as they stand when the session
  starts: a marker added, renamed or removed during a session keeps it going and does not change it. A section reads
  as its name and its measures, `Lick 2 (5-17)`.
- **Pool**: the units a session chooses from, a range such as `measures 1 to 16`, `lines 1 to 8`, `pages 1 to 4`;
  beats are chosen from a range of measures (`beats over measures 3 to 4`), and so are sections (`sections over
  measures 4 to 5`): every section those measures reach into, whole. A pool that reaches into none is refused ("The
  pool holds no marked section.").
- **Units per block** (1 until I change it, at least 1): how many units of the pool in a row a turn plays. A session
  whose units per block is below 1 is refused ("A block needs at least 1 measure."), and so is one whose pool holds
  fewer units ("A block of 5 measures does not fit in the pool's 4 measures."; beats count the pool's beats). With 1,
  a block is a unit and interleaved practice is as it was.
- **Block**: what a turn of interleaved practice plays and the random choice chooses: a run of Units per block units
  of the pool in a row, in score order. The pool's blocks are every such run, sliding by one unit and only whole ones
  (measures 1 to 6 in blocks of 2: `1-2, 2-3, 3-4, 4-5, 5-6`); a pool of exactly that many units is one block. Lines
  and pages are the fixed groups, so a block of 2 lines is two lines in a row. Beats count through the barline in
  score order, whatever the time signatures (measure 3 in 3/4, blocks of 2: `..., m3b2-m3b3, m3b3-m4b1, m4b1-m4b2,
  ...`), and a block of beats plays its beats, then the joint after its last one; its Count In is its first beat's
  measure's. The cycles, the weight rule, No consecutive repeats and the interval clock count blocks as they count
  units (a timed turn loops its block). Two blocks are the same only when they have the same first and last unit:
  one that overlaps the block before (`1-2` after `2-3`) is no repeat. A block weighs as its most difficult measure,
  so a flag weighs every block that holds its measure. **Block reading**: a block reads as its first and last unit,
  `2-3` (measures, lines or pages by their numbers), `m3b4-m4b1` (beats), and a block of one unit as that unit (`3`,
  `m3b2`); a refusal names it "The block of measures 1–2" ("The block of measure 3 beat 4 to measure 4 beat 1"), a
  block of one unit as the unit ("Measure 5").
- **A beat (unit)**: one beat of a measure as a unit of interleaved practice, or a section of interleaved click-up. Its
  beat is the unit of its measure's time signature, as in a Position (an eighth in 6/8): the beats of measures 3 to 4
  in 4/4 are 8 units, and a measure of 6/8 gives 6. The pool and the passage are still ranges of measures, every beat
  of each measure in score order (measure 3 beat 1 first), and their refusals name measures ("The pool reaches past the
  song's 64 measures.", "The pool starts before measure 1."). A turn of a beat (a step: its run of beats, first to
  last) plays it and then **the joint**. Its Count In is in the time signature and tempo of its first beat's measure,
  at the session's tempo (a step's at its tempo); during it TuxGuitar shows that beat, and grace notes before the
  beat land in it, as for a measure. A beat weighs as its measure's Difficulty flag: in a cycle each beat of a measure
  flagged 3x comes up 3 times; the beats of one measure weigh alike, so only a measure of one beat (1/4) can hold more
  than half a cycle. In readings a beat is `m3b2`; a refusal names it "Measure 3 beat 2".
- **The joint**: the beat after a turn's (or step's) last beat, in score order: the next beat of its measure, or the
  first beat of the next measure as written (after a first ending's last beat, the second ending's first beat), as
  long as a beat of that measure (an eighth after 4/4 when the next measure is in 6/8). It sounds only the notes that
  start on its first tick, each for its written length but no longer than the joint beat. A note of the turn held or
  tied into the joint is cut where the joint starts, and a note started before the turn's beat and held into it is not
  played. The joint plays even when its beat lies outside the pool or the passage; the song's last beat has none, and
  its turn ends with it. A turn ends at the joint beat's end, where the next turn's Count In starts; TuxGuitar reports
  the joint's beat as it sounds; the Metronome clicks on it; an audio track's take plays through the joint beat and
  fades out over its last 256 samples; with the interval clock every pass plays its joint.
- **No consecutive repeats** (on until I turn it off): no unit (block) is chosen for two turns in a row, also across
  cycles.
  With it on, a session is refused when its weights cannot keep that rule: with w the heaviest unit's weight and L a
  cycle's length (the weights added up), a session of up to L turns needs 2w <= L + 1, a longer one 2w <= L.
- **Complete cycle before reshuffle** (on until I turn it off): turns go in **cycles**; each cycle chooses every unit
  of the pool as many times as its weight, in a new random order, before the next cycle starts. Off, each turn chooses
  at random with chances in proportion to the weights (leaving out the unit before, with No consecutive repeats on).
- **Difficulty flag**: a measure's weight, 1x (not flagged) to 5x, kept in the song (saved with it, an undoable edit;
  a TuxGuitar file stays format 2.0, whose older readers open it and ignore the flags; other file formats drop them).
  Flagging during a session does not end it: the cycle under way keeps its turns and the next cycles use the new
  weights (every cycle none of whose turns has started playing, also when, live, its first turn is already chosen); a flag those weights could not play (see No consecutive repeats) is refused, saying why. Undoing or redoing
  a flag during a session is a flag: the same rule, the same refusal, and a refused undo or redo changes nothing.
  A line or page weighs as much as its most difficult measure, and so does a block (see Block).
- **Interleaved click-up**: a session that brings a **passage** up to speed (Molly Gebrian's "interleaved clicking
  up"). It plays a list of **steps**, worked out once when it starts: with N **sections** in play (N = 1, 2, ... up to
  all of them, one more at a time), step i (from 0) plays at **rung** i of the **tempo ladder** the sections
  `P_N[i mod length]`, where P_1 is `1`; P_2 is `1-2, 2`; and P_N, for N of 3 or more, is `1-N, N, (N-1)-N, N, ...,
  2-N, N`: the section just added alone every other step, between runs that reach back one section further each time,
  from all of them. After the last rung come the **ladder's tail** steps. Each step plays a Count In at its tempo (the
  click-up's own **"Count In before each step"**, on until I turn it off, whether or not Count In is on: in its first
  measure's time signature, Count In ticks setting its length), then its sections' measures, each once and in score
  order, its number of **passes** back to back (1 until I change it; "Count In before every pass", off until I turn it
  on, puts a Count In before each pass, and with "Count In before each step" off there is none to put); the next step follows with
  no gap, and after the last one the player stops by itself. Sections play as interleaved practice's units do (repeat
  signs inside them are not followed); a step's end is a jump in song time (takes fade, tails ring on), live as
  offline. The Percentage of Tempo, Play looped, the Loop Range and Training Mode take no part, and are as they were
  afterwards; random choice, the weight rule and the interval clock do not apply, and a flag set during a session
  keeps it and changes none of its steps. Stop, moving the position or an edit ends the session, but for the edits
  interleaved practice's session goes on through (a flag, mute and solo, markers, and their undo and redo), and
  moving the caret moves only the caret, as there; Record is refused as there; Pause keeps it, and
  Play then plays the paused step again from its Count In. **Repeat step** plays the step under way again at once, from
  its Count In, and **Previous step** the step before it (during step 1, step 1 again); the steps then go on from
  there. Paused, they choose the step Play plays from its Count In (Repeat step: the paused one, as Play would anyway).
  They are there only while a click-up is under way, playing or paused; interleaved practice's turns are no steps. As
  for interleaved practice, only TuxGuitar's own sequencer can play a session. "Step 3" counts from 1, in the order of
  the steps. The note sounding when a step is played again ends there, so its Count In sounds clicks alone, as after
  a pause.
- **Passage**: the sections of a click-up, a range of units such as `measures 9 to 11`, `lines 1 to 4`, `pages 1 to 2`
  (beats: a range of measures, `beats over measures 9 to 10`, every beat a section),
  as interleaved practice's pool is (the same fixed groups). Its first unit is **section** 1, the next section 2, and so
  on; a section is a unit, not a marker's section of the song.
- **Tempo ladder**: from its **start** to its **goal** by its **increment**, all three in percent of the written tempo
  or in bpm, as I choose (60% to 100% by 5% until I change it). Its **rungs** are start, start + increment, ... as long
  as they do not pass the goal, and the goal itself when the increment does not land on it: the last rung never passes
  the goal (60% to 72% by 5%: 60, 65, 70, 72). A ladder whose goal is its start has one rung. A step's **tempo** is its
  rung: p% plays the song at p% of its written tempo; b bpm plays it at b over the written tempo of the passage's first
  measure, so a tempo change inside the passage plays in proportion (with measure 1 at 120 bpm and measure 2 at 60, a
  step at 60 bpm plays measure 1 at 60 and measure 2 at 30).
- **Ladder's tail**: when the rungs run out before the steps with N sections in play have ended on all N of them (`1-N`), the
  pattern goes on at the goal until they have: 2 sections, 60% to 75% by 5%, end `1-2@60%, 2@65%, 1-2@70%, 2@75%,
  1-2@75%`. One section has no tail. (Not an effect's **Tail**.)
- **Steps reading**: a click-up's steps in order, each its sections (`1-3`, or `2` alone) and its rung, joined by
  `, `: `1@60%, 1-2@60%, 2@65%`, or in bpm `1-2@60 bpm`.
- **Click-up refusals**: a click-up that cannot be played as set is refused when it starts, saying why: a passage
  that starts before unit 1 ("The passage starts before line 1."), is empty (from after to: "The passage is empty.")
  or reaches past the song's last unit ("The passage reaches past the song's 64 measures."); a start below 1 ("The
  ladder starts below 1%." or "... 1 bpm."); a goal below the start ("The ladder's goal is below its start."; a goal
  equal to the start is one rung, and played); an increment below 1 ("The ladder climbs by less than 1%."); fewer
  than 1 pass ("A step needs at least 1 pass."); and group sizes below 1, as for interleaved practice. An increment
  larger than the distance to the goal is not refused: its ladder is the start and the goal.
- **A beat at a step's tempo**: where the beat falls when the song plays at that step's tempo (see Tempo ladder).
- **Random seed**: the scenarios fix the random choice by a seed (1 unless they say otherwise), so they run the same
  each time; the scenarios on choosing check the rules for every seed in a range and do not play.
- **A session under way**: an interleaved practice or click-up session started and not yet ended, playing or paused.
  What it lets through and what ends it: see Interleaved practice; the edits it goes on through are each an undo step.
- **Track and markers reading**: `track 1 reads "mute"`: the track's solo and mute, `solo`, `mute`, `solo mute` or
  `-` for neither; `the markers read "m2 Intro, m3 Verse"`: the song's markers in measure order, each `m<measure>
  <title>`, `""` for none. A marker is added, renamed and removed as the Marker editor and list do (the update and
  remove marker actions, one undo step each).
- **Practice history**: what TuxGuitar remembers of a song's **scored measures** and **practised measures**. It is
  kept in TuxGuitar's own folder, one record per song, never in the song nor beside it: what is added to it is no
  edit, no undo step, and does not mark the song modified. It only grows: an entry is never changed or taken out.
  A song with no entry yet has no record and no id.
- **The song's id** (its practice id): how a song's practice history is found again. The id the song carries; else,
  for a song opened from a file, one worked out from where that file is (so a file of another format, or a TuxGuitar
  file saved before there was a practice history, **a file that holds no id**, is known by its place, and loses its
  history when it is moved before it is saved again); else, when the history gets its first entry, a new one. Once the
  history has an entry the song carries its id (giving it one is no edit and does not mark the song modified), and
  saving it as a TuxGuitar file writes the id in the file: it then keeps its history wherever the file goes, and a
  copy saved under another name shares it. A TuxGuitar file stays format 2.0 (3.0 with audio), whose older readers
  open it and ignore the id; other file formats drop it. A song whose history has no entry is saved without one.
- **Scored measure**: one measure's score from one scored take (see Scoring: a measure's score), kept when the take's
  result is first kept: the measure, when it was scored, its score rounded to a whole number, the **tempo** the take
  was played at in percent of the measure's written tempo (the Percentage of Tempo it was recorded at), the tab track
  it was scored against, the scoring preset, and what that measure's tab was. A measure without expected notes leaves
  none. Scoring a take again leaves another. It is known by when it was scored, its measure and its tab track, so
  keeping the same result twice (a score redone) counts once. Undoing a score, or deleting its take, leaves it in the
  history: I played it. A scored measure **counts** (for automatic weights and the song map) only while the tab of
  its measure on its tab track is what it was when scored: after an edit to that measure's tab, a measure inserted or
  removed before it, or the tab track's removal, it does not, until the tab is as it was again (an undo).
  **Scores reading** (`the practice history's scores read "m1: 100 | m2: 58, 55"`): the measures that have scores, in
  order, each `m<n>:` and its scores, the newest first, whether they count or not; `""` for none. **A score's
  reading**: `58 at 80%, against track 1, Normal`. **Scores so far** (`my scored takes have scored measure 2 at "50,
  55, 58"`): what the history holds already, one scored measure per score, the oldest first, each from another take
  scored today against track 1 (or the track named) with Normal at 100% of the tempo, the tab as it is now; `on
  2026-03-01 my scored takes scored ...` the same on that day.
- **Practised measure**: time I spent on a measure: the measure, the day (as my clock has it), the **tempo** it
  sounded at in percent of its written tempo, rounded, and how long it sounded. What counts: each measure a turn of
  interleaved practice or a step of a click-up plays, once it has sounded to its end, for as long as it lasts at the
  tempo heard (every pass and every play counts again; a turn of beats counts each beat it plays, and its joint, for
  the measure that beat is in); and each measure a recording records to its end, at the Percentage of Tempo recorded
  at (every pass of a loop recording), whether or not the take is scored; a recording started within a measure
  counts the rest of that measure, for as long as it lasted. What does not: a Count In, a break, a measure
  (or beat) cut short by Stop, Pause, a move of the position or an edit; and any other playing: Play, Play looped,
  Training Mode, exporting audio. **Practice reading** (`the practice history's practice reads "m1: 4.0 s at 50%, m1:
  2.0 s at 100%"`): the time practised, added up per measure and tempo, in measure order and then by tempo, each
  `m<n>: <seconds, to a tenth> s at <tempo>%`; `""` for none. `on 2026-03-01 I practised measure 2 for 90 seconds at
  60%` says what the history holds already. `I am set to record track 2 and score my takes with the Test Detector`:
  the note detector is the Test Detector, an audio track recording input channel 1 is added as that track and armed,
  and scoring my takes is on. `the song is not modified, its practice id aside`: saved now, it would be the file saved
  last but for the id its first entry gave it.
- **Automatic weight**: a measure's weight in interleaved practice from its scores, with "Weak measures come up more
  often" on (on until I turn it off): the **band** of the average of its last **scores averaged** scored measures
  that count (fewer when it has fewer), whatever tab track or preset each was scored with; 1x for a measure with none.
  A Difficulty flag above 1x set by hand is used instead for its measure (a flag of 1x is no flag). The weight is a
  measure's weight wherever a flag's is: a line, a page, a section or a block weighs as its heaviest measure, a beat
  as its measure, and the cycles, the random choice and the weight rule's refusals count it as they count a flag.
  The weights are as the history stands when the session starts (Record is refused during a session). Nothing is
  written to the song. Interleaved click-up has no weights.
- **Band**: 1x for an average of 90 or more, 2x from 75 to under 90, 3x from 60 to under 75, 4x from 45 to under 60,
  5x under 45. The average is not rounded first: 89.67 is under 90.
- **Scores averaged** (3 until I change it, from 1 to 10): how many of a measure's last scores are averaged. A session
  set to another number is refused when it starts ("Between 1 and 10 scores are averaged."), while "Weak measures
  come up more often" is on.
- **Progress**: the practice history as I read it. The **song map**: every measure in order, by its average (as for
  an automatic weight, with the scores averaged as set, whether or not "Weak measures come up more often" is on) and
  its band, or never scored (no scored measure that counts), grouped under the markers' titles as marked sections are
  (measures before the first marker under none). **Map reading**: the measures joined by `, `, each `<average> <band>`
  (`54 4x`, the average rounded, halves up) or `-`; with markers the groups joined by ` | `, each `<title>: ` and its
  measures, the measures before the first marker first without a title. The **trend** of a range of measures (the
  whole song, a section or a measure): one point per day that has a scored or a practised measure of that range, in
  order of the days: the **score**, the average of that day's scored measures of the range (whether they still count
  or not: it is what I played then), the **tempo**, the top tempo of that day's practised measures of the range,
  however briefly it sounded, and the **minutes** practised that day. **Trend reading**: the days joined by
  ` | `, each `<date>: score <n>, tempo <n>%, <minutes, to a tenth> min`, numbers rounded, halves up; `-` for a score
  or a tempo the day has none of; `""` for no day. A scored measure's day is the day it was scored, by my clock.
  What is **selected** in Progress is the whole song (at first), a marker's section or one measure; its **summary** is
  the time practised on all its days, the **best tempo** (the top tempo of any day) and the **latest score** (the
  score of the last day that has one). How the map and the chart look (a cell per measure with its band's number on
  it, rows that wrap, the two lines on one percent axis over the minutes' bars) is lib's `TGProgressMapLook`,
  `TGProgressLegend` and `TGProgressChartLook`, checked by lib's unit tests, not by scenarios; the window is on the
  UAT page `practice-progress`.
- **Record and score this session** (Play Mode's check box for interleaved practice and click-up, one for both; off
  until I turn it on, then as at my last Start): on, the session records; off, it does not, whatever is armed (Record
  leaves its track armed). On, Start sets up what recording lacks, one after the other, and goes on by itself: the note
  detector, whose download it offers (scoring my takes stays as it was); the tab track to score against, asked with
  several; a track armed, as Record arms or adds one (see Record), which stays when the session ends. Declining any
  starts nothing, and nothing starts on another song opened meanwhile.
- **Session takes**: with "Record and score this session" on, an interleaved practice or click-up session records on the
  tracks armed as Start finds them (arming or disarming during the session changes nothing). Each **pass** it plays (each play of
  a turn, each pass of the interval clock, each pass of a click-up's step) is a take of its own on each armed track,
  from the pass's first measure to its end (a beat's joint included): the Count In and a break are in none. Each is
  scored against the tab track TuxGuitar asks for once at Start, as for a recording (the tab tracks offered, the one I
  chose last first, no question with one; declining starts nothing), with the scoring preset, whether or not scoring
  my takes is on: a session that records always scores. Its scored measures go into the practice history as the pass
  is scored. The session holds its takes, not the song, so practising makes no undo step and ends nothing; a pass cut
  short (Stop; live, Pause or the session ending) is neither scored nor kept, and Play after Pause records the pass
  played again. The punch range takes no part, in what is recorded and in what is monitored: live, an armed track
  monitored `Auto` sounds its input in every measure the session plays (`TGTrackSource`). Monitoring, input channels
  and the round trip are otherwise as for any recording. The measures played count as practised once, as the session's (not again as a recording's). A pass with
  no expected notes against the tab track is not scored, and so never kept.
- **Section** (of a session's takes): what one turn plays, its span (`TGPracticeSpan`): a unit or a block, a measure,
  a line, a marked section, measures 3-4, a beat and its joint. The same block chosen in another turn is the same
  section, and so are a click-up's sections at another step or rung.
- **The session's keep**: when the session ends (after its last turn, or Stop), once its last pass is scored, the song
  keeps, for each section and each armed track, the best-scoring take (the highest score; of equal scores, the earlier
  one; a take not scored is never kept), with its result, **kept aside**, and the other takes are dropped. The takes
  kept are numbered from the track's next take number in the order they were recorded. It is one undo step, which marks
  the song modified; a session that keeps no take makes none. Undoing it takes the takes and their results out of the
  song; the practice history keeps the passes' scores (as for any score undone).
- **Kept aside**: a take a session kept plays only where I choose it (Use this take, or choosing a take for measures):
  at each point a track plays the take chosen there, else the newest take there that is not kept aside, else nothing.
  So a measure plays after a session what it played before it: the take chosen there, the take that was newest, or
  none. Saved with the take (the take's `aside` attribute in `content.xml`; an older TuxGuitar plays it as any take).
- **Session refusals**: with "Record and score this session" on, Start is refused, saying why, before anything is offered
  or asked, when the note detector does not run on this computer ("Interleaved practice cannot record and score this
  session: the note detector is not available on this computer. Turn off Record and score this session to practise.",
  `audio.session.refusal.detector-unsupported`, `{0}` the mode), when the input chosen was not found, though it was
  looked for again, which ends what plays (as Record says it, whether or not a default one stands in), when no audio device is open to record from
  ("Interleaved practice cannot record this session: there is no audio device to record from. Choose one in Tools >
  Audio Device, or turn off Record and score this session.", `audio.session.refusal.no-device`), when the MIDI Port is
  not the TuxGuitar Synthesizer or the device has no input (as Record says it), and when the song has no tab track
  ("There is no tab track to score against."). It is refused too when the download it offered fails, with the
  download's reason. Off, a session needs none of these.
- **Pass by pass** (`the player plays pass by pass: <a>; <b>; <c>`): what the player plays on the session's first
  pass, its second, and so on (see Played notes), the last named on every pass after it.
- **The last score**: live, while a session records, TuxGuitar's turn reads the last scored pass's section (named as
  the turn names its own: a turn of interleaved practice "Measure 1", a click-up step "measure 1") and its score, rounded, after the turn ("Turn 5 of 20: Lick #3 · last: Lick #7 82"), and the rest of
  an interval clock's break a line of it ("Last: 82"); nothing pops up. With several tracks armed, the last is the last
  armed track's. It is the session's own: a pass of a session before it scored late is not its last score
  (`TGPracticeUnderWay.setLastScore(course, score)`). **The session's summary**, which Score Results opens on when the session's takes are kept: a row per
  section, in the order first played, `<section>: <n> passes, average <a>, best <b>` (the passes of the section
  scored, of every armed track, their average and the best, rounded; `1 pass`), joined by ` | `.
- **Live session takes**: live, each pass is recorded as it plays and scored while the next plays; Pause drops the
  pass paused in and Play records it again, Stop (or the session ending some other way) keeps the passes before it,
  Repeat step and Previous step drop the step's pass under way. The keep waits for the last pass's input (a round trip
  after it) and its scoring.
- **Adapt to my scores** (off until I turn it on): interleaved click-up climbs its ladder by my scores. It needs
  "Record and score this session" on (see Session takes); else its check box is greyed out, and Start is refused
  ("Adapt to my scores needs Record and score this session turned on.", `transport.click-up.refusal.adapt-unrecorded`).
  Off, interleaved click-up is as it was, recorded or not. Each **try** of a step (see Try) is decided on the scores of
  the step just played: one that **makes it** (see Made) goes on up the ladder as written, the Gebrian pattern
  unchanged; one that **misses** is played again, the same sections at the same tempo; after the **misses before a
  slower try** in a row, the next try is a **slower try**. Between steps comes **the gap**. The session ends after the
  last step is made, or by Stop: never on its own while a step keeps missing. Repeat step and Previous step move
  through the ladder's steps, not through the tries: the step they choose plays from its Count In as its first try,
  at its own tempo, its misses counted from 0. The session's takes, its summary and the practice history are as for
  any session that records: each try's passes are passes.
- **Score to go on** (90 until I change it, from 50 to 100): the score a pass needs to make it, rounded as TuxGuitar
  shows it (90 makes it, 89 misses). **Misses before a slower try** (3 until I change it, from 1 to 10): how many tries
  in a row that miss bring a slower try. While Adapt to my scores is on, a click-up set to others is refused when it
  starts ("The score to go on is between 50 and 100.", "Between 1 and 10 misses come before a slower try."); off, they
  take no part. The dialog keeps them, and Adapt to my scores, as it keeps its other fields.
- **Made**: a step's try makes it when every pass of it makes the score to go on on every armed track; a pass with no
  expected notes to score counts as made. One pass that misses is a miss: the try is decided on it without waiting for
  the scores of its other passes.
- **Try**: one playing of a step, its passes and their Count Ins, at the step's own tempo or slower. The first try at a
  step is try 1; each try after it at that step counts on (a slower try too), until the step is made or Repeat step or
  Previous step chooses one. TuxGuitar reports a try after the first at the step's tempo as the step and the try
  ("Step 5 of 23: measure 2 at 84% · try 2", `transport.click-up.try`), and a slower try as the step and the tempo it
  plays at ("Step 5 of 23: measure 2 at 84% · slower try at 80%", `transport.click-up.slower-try`); "of 23" counts the
  ladder's steps, not the tries; the last score follows as in Session takes.
- **Slower try**: the step's sections one rung of the ladder below its own: the first after the misses before a slower
  try in a row, and one rung lower again after as many more, never below the ladder's first rung (at the first rung a
  miss plays the step again). Making it there goes straight back up to the step's own tempo, the misses counted from 0;
  so does going one rung lower.
- **The gap**: after each step the player waits in silence (but what rings on) until the step's try is decided, then
  plays the next try from its Count In; TuxGuitar reports "Scoring…" (`transport.click-up.scoring`) meanwhile. Pause in
  the gap: Play plays the try decided from its Count In, or waits on until it is. Stop in the gap ends the session as
  Stop does (its takes are kept once scored). Live, the player holds its sequence on in silence (no event, the
  sequencer's length: `MidiSequenceHandler.holdTo`) at least a second ahead of where it has sent it, at the tempo the
  step ended at, and lays the try decided 50 ms after that (`MidiPractice.LEAD`; a try decided before the step's end,
  a miss on its first pass, follows it at once); the ladder climbed, it stops once the last step's end has sounded. A
  try still undecided 20 seconds after its step's end sounded (`MidiPractice.OVERDUE`: scoring never came back) counts
  as made, logged as a warning, and so does a pass whose scoring failed (the note detector broke, or refused while
  hearing); TuxGuitar's last score then reads "not scored" (`transport.practice.not-scored`). Offline nothing waits:
  each try is played, recorded and scored before the next is decided, the tries back to back; with the scoring left
  for later the session ends after the try (as Stop would), and it plays at most 50 tries. **A step's score is in**
  once the course has decided what follows it; "scoring finishing 1 second after each step" leaves the scoring a
  second, counted from when its work was left, before it finishes.
- **Tries reading** (`interleaved click-up's tries are "1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%"`): the tries
  in the order they play, each its step (see Steps reading), then ` try <n>` for a try after the first at the step's
  tempo, or ` slower at <rung>` for a slower try. **My passes scoring** (`my passes scoring "95, 80, -"`): what each
  pass scores, in the order played (`-`: nothing to score; with two tracks armed `95 and 80`, track by track); starting
  so works the tries out against them and plays nothing (lib's course alone), the try after the last decided included.

### Scoring

- **Scoring my takes**: a TuxGuitar setting (not in the song, not undoable), off until I turn it on, with the
  **scoring preset** (Relaxed, Normal or Strict; Normal until I choose another). With it on, each take a recording
  makes is scored when the recording ends, against the tab track I choose once for the whole recording: TuxGuitar asks,
  offering the song's tracks that are neither audio nor drum tracks, the one I chose last first (else the first); with
  only one such track it does not ask. Declining leaves the takes unscored. A take can be scored, or scored again, at
  any time, whether the setting is on or not.
- **Tab reading** (what a track holds): measures joined by ` | `, each `m<n>:` and its beats joined by `, `; a beat is
  its duration (`w` whole, `h` half, `q` quarter, `e` eighth, `s` sixteenth) and its notes as `<string>:<fret>`
  joined by spaces (a chord), each note followed by its effects in words (`tied`, `natural harmonic`). A measure may
  have a **triplet feel** of eighths (or sixteenths); a beat **strummed down** (or up) has a stroke of a sixteenth,
  the stroke dialog's default. Strings count
  from 1, the highest; a new guitar track is in standard tuning (string 1 E4, 2 B3, 3 G3, 4 D3, 5 A2, 6 E2).
- **Expected note**: a note of the tab track where the take is (in the measures the take covers, as the pass that
  recorded it played them), named `m<m>b<b> <string>:<fret>` (`m1b2 1:2`; a grace note `m1b2 grace 1:4`): its
  **pitch**, the one TuxGuitar plays for it (fret, string tuning and the track's transposition), its **start** in the
  take, where TuxGuitar plays it (a measure's triplet feel swinging its beat, a beat's stroke delaying each string as
  TuxGuitar strums it), and its **written length**, how long it sounds in seconds at the tempo it was recorded at (Percentage of Tempo
  included), as TuxGuitar plays it (a triplet feel's swung length, a stroke's delay taken off), a tied note's added,
  letting ring through what it rings through, staccato halved (a palm mute or a dead note, which TuxGuitar plays
  shorter, keeps its note's own length).
- **Played note**: a note the note detector hears in the take: its start, its end (**held** is end minus start), its
  pitch, moment by moment, in cents, its **loudness** (from 0 to 1: the real detector's note activation; a Test
  Detector tone's level) and whether its pitch is **fine** or the **contour's** (see Fine pitch). Its pitch, where one
  pitch is meant (tuning, pairing, a wrong pitch's reading), is the median of those; a bend pairs by its start pitch.
- **Fine pitch**: when the note detector gives a note's pitch only by its contour (the real one: thirds of a semitone),
  TuxGuitar reads the note's pitch itself from the take's own samples, at the take's rate: YIN (the cumulative mean
  normalised difference of 30 ms of samples, its lowest dip read between lags by a parabola) at each moment the contour
  gives, looking only within a semitone either side of the contour there, so it follows a bend, a vibrato or a slide.
  A note is read only while it **sounds alone**: until half a window (15 ms) before another played note starts, as a
  string rings on into the next note. A moment whose dip is not below 0.15 (and lower than the lags beside it) does not
  lock, and every moment not read or not locked takes the pitch of the nearest moment that locked. A note keeps the
  contour's pitch (a **contour** note, the fallback) when two or more expected notes sound at once (overlapping by more
  than a millisecond) while it sounds alone (a chord, notes let ring together), or when fewer than half the moments read
  lock (or none can be read). The real detector's contour is corrected
  down by one step (33.3 cents: measured a step sharp) first. **Played notes reading** (of a measure): each played note
  that starts in it, in the order they start (a lower pitch first), as `<note> fine` or `<note> contour`, joined by `, `.
- **Tuning**: the take's tuning offset is the median, over its played notes, of each one's cents from the nearest
  semitone (A4 = 440 Hz). Pitches are judged after taking it away. **Tuning reading**: `in tune` under 10 cents, else
  `about <n> cents flat` (or `sharp`), n rounded to 5.
- **Pairing**: each expected note, in the order they start (a lower string first), pairs with the played note at its
  pitch (within the preset's pitch tolerance) not yet paired whose start is nearest its own, within the early/late
  limit. An expected note left without one pairs, as a **wrong pitch**, with the played note not yet paired that
  starts nearest it within its early/late limit, but for an overtone (it never pairs as a wrong pitch). Any left after
  that is **missed**. A played note left unpaired is an **extra note** when it starts inside the take's measures; a
  note played before them (during the Count In) is not, nor is an **overtone**: a played note that sounds at the same
  moment as a louder played note (the two overlap in time), 12, 19 or 24 semitones above it (an octave, an octave and
  a fifth, two octaves), or 12 below it (a **ghost** an octave below: the real detector hears one under a low string),
  within 50 cents. The trade-off: a stray note played exactly that far above, or an octave below, a louder note that
  still sounds is not caught, and a tab note heard only as such a note is missed. A played note paired with an expected
  note at its pitch is never an overtone.
- **Presets**:

  | Preset | On time | Early/late limit | Pitch tolerance | Shortest |
  |---|---|---|---|---|
  | Relaxed | 80 ms either way | 250 ms | 50 cents | 60% |
  | Normal | 50 ms | 150 ms | 50 cents | 75% |
  | Strict | 30 ms | 100 ms | 30 cents | 85% |

  Windows are in milliseconds as heard, whatever the Percentage of Tempo; bounds belong to the inside.
- **Timing credit**: 1 when the note starts within the on-time window; beyond it, falling in a straight line to 0 at the
  early/late limit.
- **Length credit**: 1 when held at least the preset's shortest share of the written length; held shorter, held divided
  by that share. No note is judged long: every note is judged as if let ring (a string rings on after it is played). A
  chord's notes (expected notes that start together) are each judged by the longest held of the chord's notes played at
  their pitch, since its top strings fade first.
- **A note's points**: 0 for a wrong pitch or a missed note; else 0.6 + 0.25 × timing credit + 0.15 × length credit.
- **Score**: (the expected notes' points − 0.5 per extra note) ÷ the number of expected notes × 100, at least 0.
  **Pitch**: the expected notes with the right pitch ÷ the expected notes × 100. **Timing**: the timing credits (0 for a
  wrong pitch or missed note) ÷ the expected notes × 100. **Length**: the length credits (0 for a wrong pitch or a
  missed note) ÷ the expected notes judged on length × 100. A **measure's score** is the score of its expected notes
  and the extra notes that start in it; a measure without expected notes has none (read `none`). With no expected note
  judged on length, Length is 100. All are read rounded to whole numbers, halves up. Times are judged to a tenth of a
  millisecond.
- **Tab effects**, how an expected note with each is judged:

  | Effect | Judged |
  |---|---|
  | tied note | not an expected note: it adds its length to the note it continues |
  | dead note | timing only: it pairs with a played note of any pitch, and its points are its timing credit |
  | ghost note | left out when missed (not counted at all, read `not scored`); scored as any note when played |
  | palm mute | never short |
  | staccato | written length halved |
  | bend, tremolo bar dive or rise | its start pitch pairs it; it is right only if the played pitch also reaches the bend's furthest point (within the pitch tolerance) before the note ends |
  | bend (or tremolo bar) and vibrato | its start pitch pairs it, with the vibrato's tolerance; it is right only if its **held pitch** is within the pitch tolerance plus 25 cents of the bend's furthest point: the mean of the played pitch while the bend is written at that point (from the bend's first point there to the last point of the run of points at that value after it, as shares of the played note, its first moment 0 and its last 1; the moment nearest that share when it is one point alone), so the vibrato's swing either way evens out; a wrong one reads `bent to` the held pitch |
  | slide | start and pitch as any note; never short; played notes that start while it glides are not extra notes |
  | vibrato | its pitch is the played note's median, with 25 cents more tolerance |
  | harmonic | the pitch the harmonic sounds |
  | grace note | an expected note of its own, where TuxGuitar plays it, with twice the on-time window and early/late limit; not judged on length |
  | trill | right when both its pitches are played during it; timing from its first played note; not judged on length; its played notes are not extra notes |
  | tremolo picking | pitch and start as any note; not judged on length; repeated played notes of its pitch during it are not extra notes |
  | hammer-on, pull-off, tapping, slap, pop, accents, fade in | as any note |

  Dead notes, grace notes, trills and tremolo picking are not judged on length.
- **Verdict reading**: `right`; else what is off, joined by `, `: `early <n> ms` or `late <n> ms` (beyond the on-time
  window, n rounded to 5), `short <p>%` (held ÷ written length, whole percent; a chord's note, its chord's longest held);
  or `wrong pitch (played
  <note>)` (the nearest semitone, `+<c> cents` or `-<c> cents` added when within a semitone of the expected pitch but
  outside the tolerance), `wrong pitch (bent to <note>, expected <note>)`, `wrong pitch (trill without <note>)`;
  `missed`; `not scored`; `changed since scoring`. Notes are named with sharps, octave from C (E4 = MIDI 64).
  **Verdicts reading**: each expected note's name and verdict, in the order they start (a lower string first), joined by `, `.
- **Extra notes reading**: `<note> at m<m>b<b> +<n> ms` (from the nearest beat before it, n rounded to 5), joined by
  `, `; `none`.
- **Score reading** (a take's result): `score <s>: pitch <p>, timing <t>, length <l>; against track <n>, <preset>`,
  followed by `; the tab has changed in measure <m> since` (or `measures <m1>, <m2>`) when the tab track's notes in those
  measures changed after scoring: their verdicts read `changed since scoring`, and the score stays as it was. A measure
  of the take **has changed since scoring** when the expected notes it would give now differ from those it gave when
  scored, in anything scoring compares: their place in the tab, fret and key, start, written length and the rules
  their effects bring (an edit that changes none of these, such as an accent, is no change; nor is a change undone, or
  saving and opening again); a measure the take does not cover never has. **Measures
  reading**: `m<m>: <score>` for each measure the take covers, joined by `, `. A take's **score**, or its **pitch score**,
  `is at least <n>` as read (rounded). **Wrong pitches reading**: each expected note with a wrong pitch, in the order
  they start, as `<name> (played <note>)` (the nearest semitone of the played note's pitch), joined by `, `; `none`.
- **A scored take's result** is part of the song: saved with the take (with each verdict and its credits, each extra
  note, the take's tuning offset, the tab track, the preset's name and when it was scored, and, measure by measure,
  what the tab held there, so it reads the same however a later TuxGuitar sets a preset's windows, and knows when the
  tab has changed since), one undo step when made, and gone with its take (undoing the recording, deleting the take;
  undoing those brings it back). Scoring when a recording ends makes its own step after the recording's, one for all
  the takes it scored; scoring a take again is one step that, undone, brings back the result it replaced; scoring
  that keeps no result (declined, refused, nothing to score) is no undo step. A TuxGuitar without scoring opens the
  song with its takes and without the results (it reads only the elements it knows). **Scored at reading**: `take <n>
  of track <t> was scored at <yyyy-mm-dd hh:mm>`, the computer's clock then, in its time zone.
- **When a take was recorded**: the computer's clock when its recording ended, kept with the take and saved (an attribute
  of the take in `content.xml`, so a TuxGuitar that does not know it still opens the song), through undo and redo; a
  take saved before TuxGuitar kept it has none, nor has a take made by pasting. **Takes list reading**: each take, newest first, as `take <n>: <from> to <to>,
  <seconds> s, <yyyy-mm-dd hh:mm>, score <s>` (the time left out when there is none, `not scored` for the score when it
  has none), joined by `; `.
- **Listening to a take**: plays the song over the measures the take covers, from the start of the first to the end of
  the last (Count In and the Metronome as set), with that take playing on its track wherever it covers, over every
  other take and choice there, even with the track muted; **alone**, every other track is silent; **with the song**, they play as usual. Stop or its end ends it. It is
  not an edit: nothing in the song changes, nothing is undoable. Refused while recording. **Using** a take chooses it
  for the measures it covers (comping); **deleting** it from the list is deleting the take. A track is **heard** where
  the output mix takes in its tap: a muted track, a track other than the soloed ones, and every track but the take's
  while listening alone are not heard (listening, the take's track is heard even muted or not soloed). **Live** (the
  app's player on the live audio device: which measures play and which tracks are silent are played headless, the
  rest is checked by hand): listening while it listens, or while the song plays, first stops what plays, then listens;
  Stop, Pause, the end of the take or the song stopping for any reason ends it, and ending it again changes nothing;
  moving the caret while it listens moves the player as when a selection plays (within the take's measures it listens
  on from there, before them it starts again at the take's first measure, past them it ends).
- **The note detector**: what hears the played notes of a take. In TuxGuitar it is Spotify's Basic Pitch model
  (`nmp.onnx`, ICASSP 2022, Apache-2.0), run by Microsoft's ONNX Runtime for Java (MIT, CPU); the take is mixed to mono
  and resampled to 22050 Hz for it (anti-aliased), cut into Basic Pitch's windows with their overlap, and its notes made
  as Basic Pitch makes them (onsets 0.5, frames 0.3, notes of at least 127.7 ms), each note's pitch moment by moment its
  pitch contour (a third of a semitone a step, one value per 11.6 ms frame) corrected down by one step, its loudness
  Basic Pitch's amplitude (the note's mean frame activation): contour notes, whose fine pitch TuxGuitar then reads.
- **The pinned files**: what the note detector downloads, each at a pinned address, size and SHA-256:

  | File | From | Bytes | SHA-256 |
  |---|---|---|---|
  | `onnxruntime-1.31.1.jar` | Maven Central, `https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.31.1/onnxruntime-1.31.1.jar` | 50942631 | `854b4fae9b5202371eb8cd978d2e872eafb75664ef2db2f3c91f2b095b518b62` |
  | `nmp.onnx` | Spotify's basic-pitch at tag `v0.4.0`, `https://raw.githubusercontent.com/spotify/basic-pitch/v0.4.0/basic_pitch/saved_models/icassp_2022/nmp.onnx` | 230444 | `2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec` |

  48.8 MB in all (a MB is 1048576 bytes; the offer reads one decimal). ONNX Runtime 1.31.1 holds Windows x64, Linux x64
  and arm64, and macOS arm64 only. On **a computer it does not hold** (an Intel Mac, Windows on arm, any other) the note
  detector is not available: turning on scoring my takes, or scoring a take without a note detector, is refused saying
  `The note detector is not available on this computer.`, and nothing is offered or downloaded. Which computer it is
  (the system's name and processor) is a seam the scenarios set ("this computer is a Mac with an Intel processor").
- **Installing the note detector**: only once I agree to the offer (nothing is asked of the download site before). Each
  pinned file is downloaded into the **note detector's folder**, `note-detector` in TuxGuitar's user folder (where its
  settings are), as a part file; once all are there and each has its pinned size and SHA-256, they take their names.
  A download that fails or is damaged leaves the folder as it was, and turning scoring on again starts it over. **The
  note detector is installed** when every pinned file is in its folder with its pinned size and SHA-256, **damaged**
  when one is there but differs, **not installed** when one is missing. **Loading** it (the first time a take is
  scored) checks the files again, then loads the runtime jar and TuxGuitar's detector code
  (`TuxGuitar-audio-detector-basicpitch`) in a class loader of their own, so ONNX Runtime's classes come only from the
  downloaded jar; a damaged file found then is offered again as at turning on. A download asks for each pinned address
  and nothing else, by GET, with a generic user agent (`TuxGuitar`), no cookie, no query and nothing about the user or
  the song. **The offer** (`The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime,
  MIT License) is not installed. Download it now (<n> MB)?`, or `The note detector is damaged. Download it again (<n>
  MB)?`) names the licences (their notices: `NOTE-DETECTOR-NOTICE.txt` in TuxGuitar's folder) and is asked of the app
  (its download dialog), headless declined; scoring my takes stays off while it is asked. **I am told** the reason a
  download failed: `The note detector could not be installed: the download is damaged.` (a size or SHA-256 that
  differs) or `... the download site cannot be reached.` (no connection, or an answer other than the file).
- **The test site**: a web server of the scenarios on this computer (`127.0.0.1`, a free port), the download site of
  every scenario but `@detector` ones. It serves stand-ins of the pinned files at the pinned paths, each of its pinned
  file's size but of made-up bytes (so the offer reads as in TuxGuitar), in a test manifest that pins their own SHA-256;
  it can change one byte of the model, serve the runtime cut to half, or refuse connections, and records each request
  (its path and headers). The note detector installed from it is never loaded: scoring there uses the Test Detector,
  but where a scenario says otherwise.
- **The Test Detector**: the note detector of the scenarios but `@detector` ones. Like any note detector it is given
  only the take's samples. The player's tones are kept as they are played, on the audio device's clock; a take is the
  dry input, so its samples match what the player played sample for sample from where it starts: the Test Detector
  finds that place, then reports each tone that sounds in the take, cut to the take, in the take's seconds (start and
  end to the sample), its pitch every 5 ms exactly as played, through a bend, vibrato or glide (fine notes), its
  loudness the tone's level. **The Test Detector hearing by the contour** reports the same tones as the real detector
  pitches them: every 11.6 ms, the tone's pitch then rounded to a third of a semitone, contour notes, so TuxGuitar's fine
  pitch reads them from the take.
- **`@detector` scenarios** use the real one: **installed from the pinned files**, a note detector whose folder is a
  cache, the git-ignored `common/TuxGuitar-audio-detector-basicpitch/detector-cache/`, which TuxGuitar's own installer
  fills the first time from the pinned addresses (the network is needed once; a file that cannot be fetched, or differs
  from its pin, fails the scenario: it is never skipped), with the detector code its module's build makes
  (`target/classes`). They are left out of the normal run, as `@planned` ones are
  (`junit-platform.properties`), since they need the cache and the detector code built: run
  `mvn -f common/TuxGuitar-audio-detector-basicpitch/pom.xml package`, then
  `mvn -f common/TuxGuitar-audio/pom.xml test -Dtest=TestFeatures "-Dcucumber.filter.tags=@detector and not @planned"`. Their
  thresholds are measured on Woodshed Guitar's dry voice (to be confirmed).
- **How well the note detector hears** (measured 2026-11-23 by `MeasureDetector`, `src/test/resources/measure`, which
  writes `target/detector-accuracy.txt`; Woodshed Guitar's dry voice, 44100 Hz, matched within 50 ms at the semitone):
  every note of single-note parts, chords (20 of 21) and power chords heard at its semitone; onsets 1 to 8 ms early on
  average, 35 ms at worst; extra notes an octave or a fifth from those played (4 in the 16-note part, 7 in four
  six-string chords, none from sine tones); the top notes of a ringing chord heard about half as long as they ring, and
  short notes about twice as long as written (the string's ring). Shortest notes: alternating two pitches, all at 100 ms,
  14 of 16 at 75 ms, half at 62.5 ms; one pitch repeated, 15 of 16 at 167 ms, half at 125 ms (pairs merge). Pitch: the
  contour's steps of 33.3 cents, and a step sharp: sine tones in tune, or 10 cents flat, read 33.3 cents sharp, 10 cents
  sharp reads 33.3 sharp, 20 cents sharp reads 66.7 sharp (Woodshed Guitar itself is within 1 cent of its pitch). So
  the semitone is right, but a tuning offset under a third of a semitone is not heard (the take's tuning reads about
  35 cents sharp in tune). These are the figures before the fine pitch, the overtones and the length rule (2026-11-23,
  ONNX Runtime 1.23.2). **After them** (ONNX Runtime 1.31.1; notes, onsets and lengths heard as before): the notes
  pitched finely read within 0.5 cents of their pitch on Woodshed Guitar and sine tones, in tune or shifted by 10 to 40
  cents either way (within 10 cents at 167 ms, 15 at 62.5 ms, 39 at 50 ms); every single note was read finely but one of
  the 16-note part's ten (the chord's six keep the contour, as do power chords); fast runs read finely too, alternating
  two pitches or repeating one. Extra notes, overtones taken away: 1 in the 16-note part (E1, an octave below the chord's
  open E2), 5 in four six-string chords (each an octave below a low string), none from power chords, runs, low strings
  or sine tones; with ghosts an octave below taken away too, none in any of them. In the @detector part played as
  written: score 100, pitch, timing and length 100, no extra notes (97 with the E1 ghost an extra note; 87 before the
  fine pitch, overtones and length rule, length 96, 4 extra notes); in four six-string chords pitch 95, the one top
  note not heard (E4 of the A chord) missed rather than taken as a wrong pitch with an A1 ghost.
- **Played notes** ("the player plays ..."): `the notes of track <n>` is each expected note as a sine of 0.4 at its
  pitch, from where it should start, held for its written length less 10 ms (so repeated notes are heard apart), a
  chord's notes together, as heard by the player at the output (so it lands on the beat in the take); changed by `with
  <name>'s note <change>` (`<n> ms late` or `early`, `at fret <f>`, `held for <n> ms`, `<c> cents sharp` or `flat`,
  `as <note>`, `bent up <n> semitones over its first half`, `gliding up to fret <f> over its last half`, `with a
  vibrato of <c> cents either way`, `as <note> and <note> in turn, in sixteenths`, `left out`, `as a <f> Hz tone for <n>
  ms`, `quiet`: at a level of 0.1; joined by ` and `), `with <name>'s note on string <s> <change>` (one note of a chord), `without
  <name>'s note` (on string <s>, for one note of a chord), `and a <note> at <position> +<n> ms for an eighth` (`and a
  quiet <note> ...`: at a level of 0.1), or `, <c> cents flat` for every note. `The notes TuxGuitar plays for track
  <n>` is each note TuxGuitar's playback sounds for the track (its MIDI notes, triplet feel and strokes as it plays
  them, a song without repeats) as a sine of 0.4 at its key, from its start, held for its length less 10 ms. **Track 2 has a take of track 1 played by Woodshed Guitar's dry voice**:
  the take is track 1's notes rendered offline through Woodshed Guitar with no profile (from where the take starts to
  where it ends, every other track silent), as if recorded at the song's tempo; `, with <name>'s note at fret <f>`
  (`, <name>'s at fret <f>` and `and <name>'s at fret <f>` for more) renders those notes at that fret instead, the tab
  left as written. **The player plays track 1 on Woodshed Guitar's dry voice**: that render, played into the input as the
  player hears the output, so it lands on the beat in the take recorded.
- **TuxGuitar's settings** (not the song) **remember** scoring my takes and its preset (`audio.scoring.on`, `true` or
  `false`, and `audio.scoring.preset`, the preset's name in capitals, in the audio module's settings), each time I turn
  it on or off (a refused turning on is remembered off) or choose a preset. **When TuxGuitar starts** it takes the preset
  remembered (Normal when none, or one it does not know) and, remembered on, turns scoring on **quietly**: on only when a
  note detector is given or installed (checked as installing does), else off, offering nothing and downloading nothing.
- **The download** of the note detector says how far it has got, as `<n> of <total> MB` (a MB is 1048576 bytes, one
  decimal; from `0.0 of 48.8 MB` to the whole, never going back); I can **cancel** it, which leaves the folder as a failed
  download does, scoring off, and tells me `The download of the note detector was cancelled.` A note detector whose files
  TuxGuitar has loaded in this run (its runtime jar in a class loader: Windows keeps the file open) is not downloaded
  again: turning on scoring that would is refused saying `The note detector is in use until TuxGuitar restarts.
  Restart TuxGuitar, then turn on scoring my takes again to download it again.`, before anything is asked of the site.
- **Scoring in the background**: scoring a take, or a recording's takes, reads what it needs from the song first, where
  the song is edited (the takes, the tab track's expected notes where each take is, the measures' places, what the tab
  holds there, the preset), then hears and judges that copy elsewhere (the app: a thread of its own, one job after
  another), then keeps the results where the song is edited, as one undo step (one for all the takes of a recording),
  only for the takes still on their track then (a take deleted, or its recording undone, meanwhile keeps nothing; none
  kept is no undo step). The tab track asked for (and the download offered) are asked first. Scenarios score **at once**
  (all three on the scenario's thread), unless **takes are scored in the background**: then hearing and judging wait
  until **scoring finishes**. A reason it cannot score found while hearing (no note detector, it cannot be installed or
  loaded) is told by the scoring progress, not refused. **Scoring progress reading**: while a job is heard, `Scoring take <n>…
  <p>%` (n the take being heard; p, rounded down, the share of the job done: each take an equal share, a take's share
  done as far as the note detector says it has heard it: the Test Detector says halfway once, the real one after each of
  its windows), read each time it changes; then `Scored take <n>: <score>` for the take kept last (nothing kept: ``), or
  `Not scored: <reason>`. Before any job: ``.
- **A result's summary**: `score <s>: pitch <p>, timing <t>, length <l>; <tuning reading>; <counts>`. **Counts reading**:
  `right <n>, wrong pitch <n>, missed <n>, early <n>, late <n>, short <n>, extra <n>`: a note is **right** when its verdict
  reads `right`; **early** or **late** when played at its pitch beyond the on-time window, **short** when its length
  credit is under 1 (a note late and short counts in both); **extra** counts extra notes; a note not scored counts
  nowhere. **Rows reading**: each measure the take covers, `m<m>: <score>` (`none` without expected notes), or `m<m>:
  changed since scoring`; **choosing a row** goes to that measure of the tab track (its first beat). A result **says the
  tab has changed since scoring** when any measure has. **A result is gone** when its take is no longer on its track.
- **Verdict colour** of a tab note in a take's result (shown while its Results window is open): **green** right (all its
  points); **amber** played at its pitch but early, late or short (part of its timing or length points); **red** a wrong
  pitch or missed (no points); **none** for a note not scored, a note in a measure whose tab has changed since scoring,
  or a note the result does not have (another track, outside the take). A grace note's own verdict is not coloured: the
  note it leads to has its colour. **The verdict shown** for a tab note (the note under the caret): `<name>: <verdict
  reading>` of the note at that place (beat, string) the result has, named as the note in the tab is now (`m1b2 1:2:
  late 100 ms`); in a measure changed since scoring, `<name>: changed since scoring`; else ``.
- **The latest result** of a song: the scored take whose result was scored last (by when it was scored; of results
  scored at the same moment, the last in the song's order of tracks, then takes); a song without one has none.
- **Shown by the desktop** (checked by hand, not by these scenarios): the Score my takes checkbox and preset in the
  Recording window, the download dialog (offer, progress, Cancel), the question which track, the scoring progress, the
  Results window (score, sub-scores, tuning, counts, measures, the verdict of the note under the caret, Score again when
  the tab has changed), the tab's notes coloured by verdict while that take's Results window is open (extra notes are
  listed in its counts, not drawn), the Takes window (Tools > Takes...: the takes
  of the audio track at the caret, or of the one chosen in it, with Play alone, Play with the song, Stop, Show score, Use
  this take, Delete and Score or Score again) and the Results window's Listen, which opens it on that take.

## Out of scope

- Woodshed Guitar, checked by hand (the UAT page `nam-guitar-instrument`), not by these scenarios: how its editor looks
  and its file dialog, the tone of a real NAM capture, how much like a guitar it sounds, and its cost in CPU with full-size
  captures on several tracks. A NAM capture dropped on a track is `nam_captures`' (planned), not Woodshed Guitar's.
- Failure handling: a plugin that crashes or hangs, a plugin missing on another machine, an audio device unplugged
  while recording, a song opened on a device whose sample rate differs from its takes'. One narrow exception: a VST3
  plugin that hangs goes silent for each block it does not answer in time while the other tracks keep playing on their
  beats, and is restarted (on its own, with its last state) after a longer wait. An offline render (an export) waits for each block
  instead, and ends only a plugin that has not answered for 2 seconds.
- Importing audio or backing tracks from Guitar Pro 7 files (they are dropped on import today).
- Android (it shares the file reader, so it refuses a song with audio tracks as older desktop versions do).
- Recording MIDI from a MIDI input.
- Input gain inside TuxGuitar: the input level is set on the audio device.
- Editing takes beyond what the features say (trimming, fades, gain, moving a take by hand).
- What the channel's Reverb, Chorus, Tremolo and Phaser do on audio tracks and with VST3 instruments.
- Which native audio library the backend uses.
- Interleaved practice: how the desktop shows a session (the dialog, the turn shown in the Transport window, the
  Difficulty menu, smooth scroll keeping pace with the turn's tempo: checked by hand, not by these scenarios); hiding the notation while a turn plays; where the cursor rests after a session; Training Mode raising the Percentage of Tempo per cycle; units by marker (sections); with the interval clock, the
  time left in the whole session, a sound at a break's start or end, and times other than whole minutes (turns,
  sessions) and whole seconds (breaks).
- Interleaved click-up: how the desktop shows it (the dialog, the step shown in the Transport window, the Repeat step
  and Previous step buttons, smooth scroll keeping pace with the step's tempo: checked by hand; the pace is
  `MidiPlayer.getHeardScale`, the scale lib tests, applied by `TGTempoScale.millis`); a ladder that climbs down; tempos other than whole percents or bpm.
- Scoring: a history of scores over time beyond the practice history, feeding scores into the difficulty flags, scoring a microphone recording fairly (backing tracks heard
  through the room count as extra notes; a direct input is what scoring is made for), scoring live while playing, and
  how well the real note detector hears distorted tone, a capo'd acoustic or a bass (checked by hand).
