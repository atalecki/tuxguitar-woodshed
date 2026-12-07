---
title: Practice history, automatic weights and Progress
description: TuxGuitar remembers each song's scores and practice, weak measures come up more often in Interleaved Practice, and Player > Progress... shows a map of the song and a trend by day.
sidebar:
  order: 52
---

## What it tests

Commits `2ebb7964e` to `2cbe809a6` on `feature/practice-progress` (three slices). For the user:

- **Practice history.** TuxGuitar remembers, for each song, how every scored take scored each measure, and which
  measures were practised, for how long and at what tempo. It keeps this in its own folder
  (`%APPDATA%\tuxguitar\config\progress`, one `.log` file per song), never in the song: practising does not mark the
  song modified. A song is recognised by an id written into its `.tg` file when it is saved, and by where its file is
  until then (a GP5, or a `.tg` saved by an older version).
- **What counts as practised:** the measures an Interleaved Practice or Interleaved Click-Up session plays through, and
  the measures a recording records. Plain Play, Play looped, Training Mode, a Count In and the breaks do not count.
- **Automatic weights.** In Interleaved Practice a measure comes up more often the weaker its last scores are: the
  average of its last *Scores averaged* scores gives 1x (90 or more), 2x (75 to under 90), 3x (60 to under 75), 4x (45
  to under 60) or 5x (under 45); never scored is 1x. A Difficulty set by hand above 1x is used instead. Two new fields
  in **Player > Play Mode > Interleaved Practice**: **Weak measures come up more often** (on at first) and **Scores
  averaged** (1 to 10, 3 at first).
- **Progress.** **Player > Progress...** (under Play Mode) opens a window that stays open beside the score: a **song
  map** (one cell per measure with its band's number, grouped under the markers' titles) over a **trend chart** by day
  (score and top tempo as lines on one percent axis, minutes as bars under it) for the whole song, a marker's section
  or one measure.

## Setup

Close any running TuxGuitar first. Check out the last commit above and run the VS Code tasks **maven: install shared
modules**, then **app: build + run** (lib, editor-utils and the audio module changed; if the app does not show the
Progress menu item, install them by hand: `mvn -o -f common/TuxGuitar-editor-utils/pom.xml install -Dmaven.test.skip=true`
and the same for `common/TuxGuitar-audio/pom.xml`, then build again). To read this page while you test, run the task
**uat: build + view**.

- **Tools > Settings > Sound**: the sequencer is the TuxGuitar Sequencer, the MIDI Port **TuxGuitar Synthesizer**.
  **Tools > Audio Device...**: your audio interface, your guitar on an input channel.
- The note detector is installed: tick **Score my takes** in **Tools > Recording...** and accept the download if it is
  offered (see the page **Performance scoring, slice 5 (desktop)**).
- **Song A:** **File > New**, one guitar track, 8 measures of 4/4 at 100 bpm. Write four quarter notes you can play in
  each of measures 1 to 4 (measures 5 to 8 stay empty). Add an audio track on your guitar's input (**Tools > Add Audio
  Track**) and arm it. Do not save it yet.
- **Song B:** any Guitar Pro file (`.gp5`) with markers and more than 200 measures, for example
  `Anthony Stauffer - Licks 1-50 compiled.gp5` (239 measures, 50 markers).
- Open the folder `%APPDATA%\tuxguitar\config` in Explorer, to watch the `progress` folder.

## Steps

### An empty history

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | With song A open, open the **Player** menu. | **Progress...** is right under **Play Mode**. | not run |
| 2   | Choose **Progress...**. | A window titled **Progress** opens; you can still click and edit the score behind it. On top, on a white background, 8 light grey cells in one row with nothing written on them, the number **1** before the row. Under them a legend: five coloured swatches numbered 1 to 5 ("1x: 90+", "2x: 75+", "3x: 60+", "4x: 45+", "5x: under 45") and a grey one, "not scored yet". Then a greyed-out **Whole song** button and the line "Whole song: nothing practised or scored yet". The chart area reads "Nothing practised or scored here yet." | not run |
| 3   | Look in `%APPDATA%\tuxguitar\config`. | There is no `progress` folder yet, or it holds no new file: opening Progress writes nothing. | not run |

### Scores from real takes

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 4   | With **Score my takes** ticked, record measures 1 to 4 of song A, playing measures 1 and 2 as written and measures 3 and 4 badly on purpose (wrong notes, or leave half of them out). Wait for the score. | The Progress window refreshes by itself once the score is kept: cells 1 to 4 are coloured, each with a number 1 to 5 on it (measures 1 and 2 greener with a low number, 3 and 4 redder with a high one); cells 5 to 8 stay grey (no notes there). | not run |
| 5   | Rest the mouse on cell 1, then on cell 5. | A tooltip: "Measure 1: average NN, Nx" with the measure's score from the Score Results window (rounded) and the number on the cell; "Measure 5: not scored yet". | not run |
| 6   | Look at the chart and the line above it. | One blue dot (score) in the middle, at the average of the four measures' scores on the axis at the left (0 to 100), and one orange dot (top tempo) at 100; no lines yet. Their values ("NN" and "100%") are written right of the dots, unless the two dots are so close that the texts would run into each other (then neither is written; the tooltip of step 36 has them). One green bar under them on its own axis (0 to 1), today's date under it. The legend above reads Score, Top tempo (% of written), Minutes. The line reads "Whole song: 0.2 min practised, best tempo 100%, latest score NN" (four measures at 100 bpm are 9.6 seconds). | not run |
| 7   | Look at the song's tab title or **File** menu. | The song is as modified as the recording made it (a take is an edit), but opening Progress, clicking in it and the history itself add nothing: **Edit > Undo** lists the score and the take, nothing about the history. | not run |
| 8   | Look in `%APPDATA%\tuxguitar\config\progress`. | One new `.log` file. Opened in a text editor it has one line per scored measure and per practised measure. | not run |
| 9   | Click cell 3 in the map. | Cell 3 gets a dark frame. **Whole song** is enabled. The line reads "Measure 3: … latest score NN" with measure 3's own score; the chart shows that measure's dots and a shorter bar. | not run |
| 10  | Press **Whole song**. | The frame goes, the button greys out, the chart and the line are the whole song's again. | not run |
| 11  | Record measures 1 to 4 twice more, playing measure 3 well this time. | After each score the map refreshes: cell 3's number goes down (towards 1) as its average of the last 3 scores rises. The chart still has one day; its bar grows. | not run |
| 12  | **Edit > Undo** until the scores and takes are gone from the song. | The map and the chart stay as they were: what you played stays in the history. | not run |
| 13  | Change one note of measure 2 in the tab (another fret). | Cell 2 turns grey at once (its scores were for other notes). The chart is unchanged. **Edit > Undo**: cell 2 is coloured again. | not run |

### Automatic weights

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 14  | Open **Player > Play Mode**, choose **Interleaved Practice**. | Under "Complete cycle before reshuffle": **Weak measures come up more often**, ticked, and **Scores averaged**, showing 3. | not run |
| 15  | Try to type 0 and 25 in Scores averaged. Untick the box, then tick it again. | The field will not go below 1 or above 10. It is greyed out while the box is unticked. | not run |
| 16  | Note the numbers on cells 1 to 4 of the map (say 1, 1, 2, 4). Each turn plays **A measure**, Loop Range measures 1 to 4, "Complete cycle before reshuffle" on, Number of turns = the sum of those numbers (8 in the example). **Start** and count how often each measure plays (Transport window: "Turn n of 8: Measure m"). | Each measure plays as many turns as the number on its cell: the weak measure most often. Nothing in the song changed: **Composition > Difficulty** of those measures is still 1x. | not run |
| 17  | Put the caret in the weakest measure and set **Composition > Difficulty** to **2x**. Start the same session with Number of turns adjusted (the sum with 2 for that measure). | That measure now plays twice per cycle: the flag set by hand is used instead of its score. Set Difficulty back to 1x. | not run |
| 18  | Untick **Weak measures come up more often**, Number of turns 8, Start. | Every measure plays equally often (2 turns each). | not run |
| 19  | Open Play Mode again. | The box is still unticked and Scores averaged still shows what you left. | not run |
| 20  | Tick the box, set Scores averaged to **1** and start a session of 1 turn. When it has ended, look at the map in the Progress window. | Each cell now shows the band of its **last** score only: a measure whose last take was good shows 1 even if earlier ones were bad. Set Scores averaged back to 3 with another 1-turn session. | not run |

### What counts as practised

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 21  | Note the minutes in the summary line. Play the song with plain **Play** from measure 1 to the end, then with **Play looped**, then in **Training Mode** for two loops. Stop. | The minutes do not change, and the chart is the same. | not run |
| 22  | Play Mode > Interleaved Practice: A measure, measures 1 to 4, Tempo given in percent, Tempo **60**, 4 turns, Count In before each turn on. Start and let it finish. | When the player stops the Progress window refreshes: the minutes grew by about 0.3 (4 measures at 60 bpm are 16 seconds; the Count Ins are not counted). Best tempo stays 100% (the top tempo of the day), and the orange dot stays at 100. | not run |
| 23  | Start the same session at Tempo **120** percent and stop it with **Stop** in the middle of the second turn. | The minutes grew by one measure only (2 seconds, about 0.03: the line may show the same tenth); best tempo reads **120%**, the chart's percent axis now goes up to 125, and the orange dot is at 120. | not run |
| 24  | Play Mode > **Interleaved Click-Up** over measures 1 to 2 from 50% to 100% by 25%. Let it run. | After it ends the minutes have grown by the time of its steps. Best tempo stays 120%. | not run |
| 25  | Untick **Score my takes**. Record measures 1 to 2. | The minutes grow by about 0.1 (4.8 s); no cell changes (the take was not scored). | not run |

### Whose history: restart, Save As, a file without an id

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 26  | Close TuxGuitar without saving song A. Start it again (task **app: run**). **File > New**, **Player > Progress...**. | The new song's map is all grey: song A was never saved, so its history cannot be found again (it stays in the folder under an id nothing carries). | not run |
| 27  | Build song A again (or any short song with notes), score a take, then **File > Save As** `study.tg`. Close TuxGuitar, start it, open `study.tg`, open Progress. | The map, the chart and the summary are as before closing. | not run |
| 28  | **File > Save As** `copy.tg`. Close the song. In Explorer move `study.tg` to another folder and rename it. Open the moved file, then `copy.tg`. | Both show the same history as step 27: the id travels in the file. | not run |
| 29  | Open song B (the `.gp5`). Run one turn of Interleaved Practice on **A marked section**. Close TuxGuitar, start it, open the same `.gp5`. Open Progress. | TuxGuitar closed without asking to save (practising is no edit). The practised section's minutes are there (summary and chart): a file without an id is known by where it is. The `.gp5` was not changed on disk. | not run |
| 30  | Copy the `.gp5` to another folder in Explorer and open the copy. | Its history is empty: it holds no id and is somewhere else. | not run |

### The map and the chart: a long song, markers, sizes, themes

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 31  | With song B (the original) open, look at the map. | Each lick's title stands above its own row(s) of cells; cells are as large as in song A; the map has a vertical scroll bar and scrolls with it. The legend and the chart stay in place while the map scrolls. | not run |
| 32  | Click a marker's title. | The title gets a frame; the summary line starts with that title; the chart is that section's. Click a cell of another lick: the frame moves to the cell, the line reads "Measure N: …". | not run |
| 33  | Make the window narrower and wider, shorter and taller. | The rows hold fewer or more cells, never smaller ones; no cell is cut off at the right edge. The legend goes on in a second row when it no longer fits in one, and nothing of it is cut. The chart fills the rest: axis numbers, dates and the legend stay readable and do not overlap. | not run |
| 34  | Click the tab of another open song (open song A's file beside song B). | The window shows that song's map and chart at once, on **Whole song**. | not run |
| 35  | Leave the Progress window open and start an Interleaved Practice session. | The window stays open and usable during the session (you can click cells); **Progress...** in the Player menu is not greyed out. | not run |
| 36  | Practise or score the same song on two more days (or wait: come back to this step tomorrow). | The chart has one point per day at its date, joined by a blue line for the score and an orange line for the top tempo, one bar per day; days further apart are further apart on the chart. Resting the mouse over a day shows "2026-…: score NN, top tempo NN%, N.N min". | not run |
| 37  | Close TuxGuitar. In Windows **Settings > Accessibility > Contrast themes** choose a dark theme (for example Night sky) and apply it. Start TuxGuitar, open Progress on a song with a history. Afterwards set the contrast theme back to None. | The window's background is the theme's dark one and its texts are light. The cells keep their colours and their numbers stay readable; grey cells, grid lines, both lines, their dots and the bars are clearly visible against the dark background. With the usual light Windows theme (all the other steps) the same holds on the light background. | not run |
| 38  | Look at the map without relying on colour (squint, or take a screenshot and make it greyscale). | Every scored cell can still be told by the number on it; a cell without a number is one never scored. | not run |

## Notes

- New texts (the Progress window, "Weak measures come up more often", "Scores averaged") are in English only, like the
  other practice words; other languages show the English text.
- The map averages as many scores as Interleaved Practice was **last started** with (3 until a session is started in
  this run of TuxGuitar); the form's fields are remembered for the run of TuxGuitar, like its other fields.
- Red and green are not told apart by everyone, and a five-step red-to-green scale cannot pass a colour-blind check;
  that is why every scored cell carries its band's number. Report cells whose number is hard to read.
- TuxGuitar's skins (**Tools > Settings > Skins**, the "-dark" ones too) change its icons only; its windows take
  their colours from Windows, so step 37 uses a Windows contrast theme. The Progress window reads those colours when
  it opens: a theme changed while it is open shows after closing and reopening it.
- Whether the mouse wheel scrolls the map depends on the toolkit; report it if it does not.
- Already covered by tests (not to be checked by hand): which scores a take leaves and that undo, redo and deleting do
  not change them; what counts as practised to the tenth of a second; the id in the file and old readers ignoring it;
  the weights' arithmetic; the map's readings, groups and stale scores; a day's score, top tempo and minutes; where
  every cell, tick, line point, bar and date lies for a given size; an empty history, a single day, 300 measures.
- Step 16: with "No consecutive repeats" on, a pool where one measure weighs more than all others together is
  refused; untick it if Start says so.
- Step 26 is how a song never saved behaves by design: its history is found again only once it has been saved.
- If a history cannot be read or written (folder not writable), TuxGuitar goes on and writes a warning in its log;
  nothing is shown on screen.
