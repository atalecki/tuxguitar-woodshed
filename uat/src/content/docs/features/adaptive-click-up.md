---
title: Adaptive click-up (adapt to my scores)
description: With a track armed, Interleaved Click-Up waits for each step's score, plays a missed step again, and after a few misses in a row plays it one rung slower before going back up.
sidebar:
  order: 54
---

From commit `bf7a47b0e` on, tick **Record and score this session** in Play Mode instead of arming a track before Start: see
[Recording a practice session](../session-checkbox/). This page tests the older commit it names.

## What it tests

Commit `5b250eb06` on `feature/adaptive-click-up` (the desktop slice, after `3f1f0cf02`, `7e11bac91` and `b5b10a51f`; the engine is `f83e1252d` to `aab9cfdfa`,
the lib domain `876c08164` to `f83e1252d`). For the user:

- **Three new fields** in **Player > Play Mode > Interleaved Click-Up**, under "Count In before every pass":
  **Adapt to my scores** (a check box, off at first), **Score to go on** (50 to 100, 90 at first) and **Misses before a
  slower try** (1 to 10, 3 at first). The two numbers are greyed out unless Adapt to my scores is ticked. All three are
  greyed out, and Adapt to my scores is unticked, while no track is armed. They are remembered for the app's run, like
  the other click-up fields.
- **The gap.** Adapting, after each step the player waits in silence until that step's score is in. The Transport
  window's label reads **"Scoring…"** meanwhile. Then the next step, or the same step again, starts with its Count In.
- **A missed step plays again.** A step whose pass scores below the score to go on plays again at the same tempo. The
  label then adds "· try 2", "· try 3" and so on.
- **A slower try.** After as many misses in a row as the field says, the next try plays the same measures one rung
  slower ("· slower try at 60%"). Making it there goes straight back to the step that was stuck, at its own tempo.
  Each further run of misses goes another rung down, never below the start tempo.
- **Off is as before.** With Adapt to my scores off, or nothing armed, Click-Up plays exactly as before: no gap, no
  tries.

## Setup

Close any running TuxGuitar first. Check out the commit above and run the VS Code task **app: build + run**. It builds
every changed module (lib, editor-utils, audio, the desktop) from the sources, then starts the app. By hand, from the
repository root:

```
cd desktop\build-scripts\tuxguitar-windows-swt-x86_64
mvn -q -DskipTests verify
cd target\tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64
"C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot\bin\java.exe" -cp "lib\*;share;dist" -Dtuxguitar.home.path=. -Dtuxguitar.share.path=share -Djava.library.path=lib app.tuxguitar.app.TGMainSingleton
```

To read this page while you test, run the task **uat: build + view**.

- **Tools > Settings > Sound**: the sequencer is the TuxGuitar Sequencer, the MIDI Port **TuxGuitar Synthesizer**.
  **Tools > Audio Device...**: your audio interface, your guitar on input channel 1.
- The note detector is installed: tick **Score my takes** in **Tools > Recording...** and accept the download if it is
  offered.
- **The song:** **File > New**, one guitar track, 8 measures of 4/4 at 100 bpm. Write four quarter notes you can play
  in measure 1. Add an audio track on input channel 1 (**Tools > Add Audio Track**). In its **Audio Track Settings**
  set Monitoring to **Auto**, so you hear yourself while it records. Do not arm it yet.
- Open the Transport window (**Player > Transport**) to see the step label under the position.
- Leave **Transport > Count In** off: each step has its own Count In.

At 100 bpm written, 60% is 60 bpm (a measure lasts 4 seconds), 80% is 80 bpm (3 seconds) and 100% is 100 bpm
(2.4 seconds). A pass that plays the four notes scores about 100. A pass that leaves out one of the four notes scores
about 75. Both are measured against the score to go on, 90 unless you change it.

## Steps

### The fields

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | With the audio track **not** armed, open **Player > Play Mode** and choose **Interleaved Click-Up**. | Under "Count In before every pass": an unticked **Adapt to my scores** check box, **Score to go on: 90** and **Misses before a slower try: 3**, all three greyed out. The steps line ("… steps") comes after them. | not run |
| 2   | Close Play Mode. Arm the audio track (**Tools > Arm / Disarm Track**, the caret on it). Open Play Mode > Interleaved Click-Up again. | **Adapt to my scores** can now be ticked. It is unticked, and the two number fields are still greyed out. | not run |
| 3   | Tick **Adapt to my scores**, then untick it, then tick it again. | Ticked, **Score to go on** and **Misses before a slower try** are enabled. Unticked, they are greyed out again and keep their values. | not run |
| 4   | With it ticked, click the up arrow of **Score to go on** past 100, then type 120 and press Tab. Do the same downwards: the down arrow past 50, then type 30 and Tab. | The field never holds a value outside 50 to 100: the arrows stop at 100 and at 50, and a typed 120 or 30 does not stay (the field comes back to a value from 50 to 100). | not run |
| 5   | Do the same with **Misses before a slower try**: past 10 and below 1, by the arrows and by typing 11 and 0. | The field never holds a value outside 1 to 10. | not run |
| 6   | Set the click-up: Each section is **A measure**, Loop Range measures **1 to 1**, Tempo given in **Percent of the written tempo**, Start tempo **60**, Goal tempo **100**, Increment **20**, Passes per step **1**, **Count In before each step** ticked. Adapt to my scores ticked, Score to go on **90**, Misses before a slower try **2**. | The steps line reads "3 steps" (60%, 80%, 100%). | not run |

### Adapting, live

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 7   | Press **Start** (if **Score Against** asks for a tab track, choose the guitar track). Play measure 1 cleanly in step 1. | A Count In of 4 clicks, then measure 1 at 60%. The label reads "Step 1 of 3: measure 1 at 60%". | not run |
| 8   | Watch and listen right after step 1's measure ends. | Silence: no clicks, no notes. The label reads only **"Scoring…"**, and the caret stays on measure 1. No rest overlay covers the main window. The silence lasts about one to two seconds (the first one of a session can take a second more, while the note detector loads), then step 2's Count In starts. | not run |
| 9   | Look at the label during step 2. | "Step 2 of 3: measure 1 at 80% · last: measure 1 100" (or a score near 100: the one step 1 got). | not run |
| 10  | In step 2, leave out the third note on purpose. | After its "Scoring…" gap, step 2 plays again at 80%, with its Count In. The label reads "Step 2 of 3: measure 1 at 80% · try 2 · last: measure 1 75" (or near 75). | not run |
| 11  | In step 2's try 2, leave out the third note again (the second miss in a row; the field says 2). | After the gap, the same measure plays one rung slower: you hear 60% (a slower Count In and measure). The label reads "Step 2 of 3: measure 1 at 80% · slower try at 60% · last: measure 1 75". | not run |
| 12  | Play the slower try cleanly. | After the gap, step 2 plays again at its own tempo, 80%: "Step 2 of 3: measure 1 at 80% · try 4 · last: measure 1 100". | not run |
| 13  | Play step 2's try 4 cleanly, then step 3 (100%) cleanly. | After try 4's gap, step 3 counts in: "Step 3 of 3: measure 1 at 100% · last: measure 1 100". After step 3 and its "Scoring…" gap, the session ends by itself: the player stops and the label empties. | not run |
| 14  | Look at **Score Results**, which opens on the session's summary a moment after the end. | One row for measure 1 that counts every try's pass: "Measure 1: 6 passes, average …, best …" (step 1, step 2 tries 1, 2 and 4, the slower try, step 3). The Takes window holds one kept take of measure 1. | not run |

### The gap: Pause, Stop, Repeat Step, Previous Step

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 15  | Start the same click-up. After step 1's measure, while the label reads "Scoring…", press **Pause**. Wait five seconds, then press **Play**. | While paused, nothing sounds and the label stays "Scoring…". Play starts step 2's Count In at once (step 1's score came in while you waited). If you press Play before the score is in, the silence goes on with "Scoring…" until it is, then the Count In starts. | not run |
| 16  | During step 2, leave out a note. In the "Scoring…" gap after it, choose **Player > Repeat Step**. | Step 2 starts again at once from its Count In, as its first try: the label reads "Step 2 of 3: measure 1 at 80% · last: measure 1 75" (or near 75), with no "· try". The misses start again from 0: one more miss gives "· try 2", not a slower try. | not run |
| 17  | In step 2's try 2 (miss once more to get there), choose **Player > Previous Step** while it plays. | Step 1 plays from its Count In at 60%, as its first try ("Step 1 of 3: measure 1 at 60%"). Play it cleanly: step 2 follows as its first try again. | not run |
| 18  | In the "Scoring…" gap after any step, press **Stop**. | The session ends there: silence, the label empties. A moment later Score Results opens on the summary, counting the passes played to their end; the Takes window holds the kept take. | not run |

### Not scored

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 19  | Nothing to do on purpose: a pass reads "not scored" only when its scoring fails, or when its score has not come in 20 seconds after it ended. Note whether you ever saw it during the steps above. | If it showed: the label read "· last: measure 1 not scored", the click-up went on as if the pass had made the score to go on, and the log (**Help > Open log folder**) has a WARN line, "could not be scored" or "was not scored in time". Leave this step "not run" if it never showed. | not run |

### Off, or nothing armed: as before

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 20  | Track armed, **Adapt to my scores** unticked, the same click-up. Start, and leave out a note in step 2. | No "Scoring…" gaps: each step's Count In follows the step before at once, as before. Step 3 follows step 2 whatever it scored; the label never says "· try" or "slower try" (it still adds "· last: …"). | not run |
| 21  | Stop. Disarm the audio track. Open Play Mode > Interleaved Click-Up and tick nothing. | Adapt to my scores is greyed out and unticked, and the two numbers are greyed out but keep 90 and 2. | not run |
| 22  | Press **Start**. | No refusal and no question: the click-up plays as written, recording nothing (Score Results does not open at the end). | not run |
| 23  | Stop. Arm the audio track again and open Play Mode > Interleaved Click-Up. | Adapt to my scores is enabled and unticked (the last start did not adapt); Score to go on 90 and Misses 2 kept. | not run |

## Notes

- **Start refused with nothing armed:** "Adapt to my scores needs a track armed to record from." is how TuxGuitar
  refuses an adaptive click-up started with no track armed. Play Mode cannot start one (the box is unticked and greyed
  out without an armed track), so you cannot see the refusal in the app; the tests cover it.
- **Arming while Play Mode is open:** the fields follow a track armed or disarmed while the window is open, but Play
  Mode is a modal window, so the arm command cannot be reached until you close it. Steps 1 and 2 reopen it instead.
- **Offline adaptive practise** (playing the tries rendered offline, each scored before the next is decided) has no
  menu item in the desktop app; the spec scenario "offline, the tries are played and scored one after the other, each
  decided on the step before" covers it.
- Already covered by tests: the ladder's decisions (every pass of a step must make the bar, the first miss decides,
  the slower-try rules, never below the first rung, with two armed tracks both must make it), the gap held in silence
  and "Scoring…" during it, the next try laid within 0.05 s of the decision, Pause, Stop, Repeat Step and Previous Step
  in the gap, the 20-second safety timeout, the summary counting each try's passes, and no rest overlay in the gap.
  These steps check what you see and hear.
- The new field names are in English only, like the other practice words.
