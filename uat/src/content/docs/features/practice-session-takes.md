---
title: Recording and scoring takes during practice sessions
description: With an audio track armed before Start, Interleaved Practice and Click-Up record every pass, score it into the practice history, show the last score, and keep the best take of each section when the session ends.
sidebar:
  order: 53
---

From commit `bf7a47b0e` on, tick **Record and score this session** in Play Mode instead of arming a track before Start: see
[Recording a practice session](../session-checkbox/). This page tests the older commit it names.

## What it tests

Commits `d2e008f6c` to `dc46d085a` on `feature/practice-session-takes` (three slices). For the user:

- **Only with a track armed before Start.** An Interleaved Practice or Interleaved Click-Up session records only when an
  audio track is armed when you press Start. With nothing armed, a session is exactly as before. Record stays refused
  during a session.
- **Asked once at Start.** With more than one tab track, the **Score Against** question asks which one to score
  against, the one you chose last picked first; **Cancel** starts nothing. With one tab track there is no question.
- **Refused at Start, saying why,** with a track armed: when the note detector is not installed or not available on
  this computer, when no audio device is open to record from, and when the song has no tab track.
- **Every pass is a take and a score.** Each pass (each play of a turn, each pass of the interval clock, each pass of
  a click-up step) is recorded from its first measure to its end, the Count In and the breaks in none, and scored
  while the next one plays. Its scores go into the practice history (Progress) at once.
- **The last score is shown, nothing pops up.** The Transport window's turn label adds the last scored pass:
  "Turn 3 of 4: Measure 2 · last: Measure 1 82" (a click-up step names it as a step does: "· last: measure 1 75"). In
  an interval-clock break the rest overlay has a fourth line, "Last: 82".
- **At the end the song keeps the best take of each section, as one undo step,** once the last pass is scored, and the
  other takes are dropped. **Score Results** opens on the session's summary: one row per section, "Measure 2: 2
  passes, average 88, best 100". The kept takes are **kept aside**: the song still plays what it played before (a
  measure's chosen take, or the newest one there before the session, or nothing); **Use This Take** plays one.
- **Pause, Stop, Repeat Step:** the pass paused in is dropped and recorded again when you press Play; Stop keeps the
  passes before it (the pass cut short is neither scored nor kept); Repeat Step and Previous Step drop the step's pass
  under way.

The new texts (the no-device refusal, the summary view of Score Results) are in English only, like the other practice
words.

## Setup

Close any running TuxGuitar first. Check out the last commit above and run the VS Code tasks **maven: install shared
modules**, then **app: build + run** (lib, editor-utils and the audio module changed; if the app misses the changes,
install them by hand: `mvn -o -f common/TuxGuitar-editor-utils/pom.xml install -Dmaven.test.skip=true` and the same
for `common/TuxGuitar-audio/pom.xml`, then build again). To read this page while you test, run the task **uat: build +
view**.

- **Tools > Settings > Sound**: the sequencer is the TuxGuitar Sequencer, the MIDI Port **TuxGuitar Synthesizer**.
  **Tools > Audio Device...**: your audio interface, your guitar on input channel 1.
- The note detector is installed: tick **Score my takes** in **Tools > Recording...** and accept the download if it is
  offered (page **Performance scoring, slice 5 (desktop)**).
- **The song:** **File > New**, one guitar track, 8 measures of 4/4 at 100 bpm. Write four quarter notes you can play
  in each of measures 1 to 4. Add an audio track on input channel 1 (**Tools > Add Audio Track**); in its **Audio
  Track Settings** set Monitoring to **Auto**, so you hear yourself while it records. Do not arm it yet.
- Open the Transport window (**Player > Transport**) to see the turn label, and keep the Takes window
  (**Tools > Takes...**, the audio track chosen) open beside the score.

## Steps

### Nothing armed: as before

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | With the audio track **not** armed, open **Player > Play Mode**, choose **Interleaved Practice**, each turn **A measure**, Loop Range measures 1 to 4, 2 turns, Plays per turn 1. **Start**, play along. | No question. A Count In, then two turns, as before. The turn label never says "last:". Nothing opens at the end; the Takes window still says "This track has no takes."; **Edit > Undo** offers nothing from the session. | not run |

### Arming before Start, the question and the refusals

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 2   | Arm the audio track (**Tools > Arm / Disarm Track**, the caret on it). Start the same session (one tab track). | No question: it starts at once with the Count In. Let it run to its end. | not run |
| 3   | Add a second guitar track (**Track > Add Track**), name it "Lead". Start again. | Before anything plays, **Score Against** opens: "Score the takes against which track?", a drop-down offering "1: …" and "3: Lead" only (not the audio track), track 1 chosen first. | not run |
| 4   | Press **Cancel**. | The dialog closes and nothing starts: no Count In, the label stays empty, no error message. | not run |
| 5   | Start again, choose **3: Lead**, press **OK**, then press **Stop** at once. Start once more. | The question opens with **3: Lead** chosen first (your last pick). Choose **1: …** and **OK**: the session starts. Stop it. Remove the "Lead" track. | not run |
| 6   | During a session started with the track armed, open the **Tools** menu. | **Record** is greyed out (a session's own recording is not Record's); the session goes on. Close the menu and Stop. | not run |
| 7   | Close TuxGuitar. Rename the folder `%APPDATA%\tuxguitar\note-detector` to `note-detector-off`. Start TuxGuitar, open the song again (or redo the setup), arm the audio track, Start. | Refused at once with an error message: "Interleaved practice records the armed tracks and scores every pass, but the note detector is not installed: turn on Score my takes in the Recording window to download it, or disarm the tracks." Nothing plays; nothing is downloaded. Close TuxGuitar, rename the folder back to `note-detector`. | not run |
| 8   | With the interface unplugged (or its driver off), start TuxGuitar: **Help > Open log folder** shows "TuxGuitar audio: no device (…)" in the log. Arm the audio track and Start. | Refused: "Interleaved practice records the armed tracks, but there is no audio device to record from: choose one in Tools > Audio Device, or disarm the tracks." Nothing plays. Disarm the track and Start: the session plays (through Java Sound) without recording. Close TuxGuitar and plug the interface back in. | not run |
| 9   | **File > New**; add an audio track; remove the guitar track (**Track > Remove Track**, the caret on it); arm the audio track; open Play Mode > Interleaved Practice and Start. | Refused: "There is no tab track to score against." Nothing plays. Close that song without saving and open the test song again. | not run |

### A session that records

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 10  | Arm the audio track. Interleaved Practice: A measure, measures 1 to 4, 4 turns, Plays per turn 2, "Count In before every loop" off. **Start** and play every pass as written, but miss the first note of the first pass of turn 1 on purpose. During each Count In, strum a loud chord. | Each turn plays its measure twice; you hear your guitar (monitoring Auto) in every measure. No window pops up during the session. | not run |
| 11  | Watch the turn label during step 10. | During pass 1 of turn 1: "Turn 1 of 4: Measure N (play 1 of 2)". A moment after pass 1 ends, while pass 2 plays, it adds "· last: Measure N 75" (or near it: one note missed); later "· last: Measure N 100" and so on, always the pass scored last. | not run |
| 12  | When the session ends (after turn 4). | A moment later (the last pass is scored), **Score Results** opens on the session's summary: the first line "Practice session: the best take of each section is kept on its track.", the list headed "Sections (choose one to go there)" with a row per measure played, in the order first played, e.g. "Measure 3: 2 passes, average 88, best 100"; Score Again and Listen are hidden, the tab has no verdict colours. | not run |
| 13  | Click a row of the summary. | The caret goes to that measure's first beat in the guitar track. The summary stays. | not run |
| 14  | Look at the Takes window. | One take per measure practised (not one per pass), numbered in the order recorded, each "take n: mXb1 to mYb1, 2.4 s, score NN" (one measure at 100 bpm is 2.4 s): the best score of that measure's passes. | not run |
| 15  | Choose a kept take and press **Play Alone**. | It starts on the measure's first note: the chord you strummed in the Count In is not in it. | not run |
| 16  | Put the caret on measure 1 and press Play (no practice mode: Player > Play Mode > Simple Mode first). | The audio track plays nothing in measures 1 to 4: the kept takes do not change what the song plays (the track had no take before). | not run |
| 17  | In the Takes window choose the take of measure 2 and press **Use This Take**, then Play from measure 2. | Now measure 2 plays that take. **Edit > Undo** once to take the choice back. | not run |
| 18  | **Edit > Undo** once. | The session left one undo step: after one Undo the kept takes are gone from the Takes window ("This track has no takes."), and a second Undo goes on to whatever you did before the session. **Edit > Redo** once brings the kept takes back with their scores. | not run |
| 19  | Open **Player > Progress...**. | Measures 1 to 4 have scores from every pass scored (the map coloured, the chart a point for today), also after the undo of step 18. | not run |
| 20  | **File > Save As** a `.tg` file, close it, open it again; look at the Takes window and play from measure 1. | The kept takes are still there with their scores, and still do not play until you choose one (Use This Take). | not run |

### Takes that sounded before

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 21  | With the track armed, record measure 2 with Record (Simple Mode, Record from measure 2, stop after it). Then run a session of measures 1 to 2, 2 turns, and play along. Play the song from measure 1 afterwards. | Measure 2 still plays your recording from before the session (not the session's take); measure 1 plays nothing. | not run |

### Pause, Stop and Repeat Step

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 22  | Start a session of measures 1 to 4, 2 turns, Plays per turn 2. Press **Pause** half way through the second pass of turn 1, wait, then press Play. | The paused pass plays again from a Count In, and the turn goes on. At the end, the summary counts 2 passes for that measure (the paused pass is not counted, the replayed one is). | not run |
| 23  | Start the same session and press **Stop** half way through the second pass of turn 2. | The session ends there. A moment later Score Results opens on the summary: turn 1's measure with 2 passes, turn 2's measure with 1 pass (the cut pass is neither scored nor kept). | not run |
| 24  | Choose **Interleaved Click-Up**, measures 1 to 1, from 60% to 100% by 20%, passes per step 2. Start and play along; during the second step, choose **Player > Repeat Step** half way through its first pass. | The step starts again at once. The turn label reads "Step 2 of 3: measure 1 at 80% · last: measure 1 NN" once step 1's pass is scored: the last section named in lower case, as the step names its own. At the end, the summary's row for measure 1 counts the step passes played to the end only. | not run |

### The interval clock

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 25  | Interleaved Practice, measures 1 to 4, **Interval clock** on: Minutes per turn 1, Break 10 seconds, Session length 3 minutes. Start and play along. | During each break the rest covers the main window: "Rest", the time left large, "Next: Measure N", and, from the first break on (a pass is scored by then), a fourth line "Last: NN". All four lines fit inside the overlay, none cut off at the foot, also with the window made small (try it during a break). | not run |
| 26  | Let the session run to its end. | The breaks are in no take (the Takes window's takes are each one measure long), and the summary rows count the passes of each turn. | not run |

## Notes

- Already covered by tests: one take per pass, the Count In and breaks in none; each pass scored into the practice
  history; the best take per section kept as one undo step, aside, the song still playing what it did before; undo
  and redo; practice counted once; the refusals (detector missing or unsupported, no tab track, no audio device); the
  question asked once and Cancel starting nothing; live passes with Pause, Stop and Repeat Step; the last score's
  wording in the label and the rest, also not showing a previous session's late score; the summary's rows; an armed
  track monitored on Auto sounding its input in every measure of a session, the punch range set or not (the desktop
  has no way to set a punch range, so that part is not checked here). These steps check what you see and hear.
- With two armed tracks each keeps its own best take per section, and the summary counts both tracks' passes; not
  part of these steps.
- The summary view stays in Score Results until a take is shown there again (scoring a take, Show Score in the Takes
  window, or the menu item opening the latest result).
