---
title: Interleaved Practice rest overlay
description: During an interval-clock break a large countdown covers TuxGuitar's main window, so the rest is a real rest.
sidebar:
  order: 49
---

## What it tests

Commits `e3f1c7b5f` to `330cbe7d8` on `feature/play-mode-training`. With the interval clock, the break between two turns used to show
only as a small label in the Transport window ("Break, 0:12 left. Next: Line 7"). Now, while a break counts down, a dark
overlay covers the content of TuxGuitar's main window (everything below the menu bar). It shows three lines:

- **Rest**
- the time left, very large ("0:12")
- what comes next, smaller ("Next: Line 7", "Next: Measure 3 beat 2", "Next: Lines 4–5")

Only Pause or Stop lifts it before the break ends. It has no button, Esc does nothing, and clicks on it do nothing. The
menu bar and the separate Transport window stay usable.

## Setup

Check out the last commit above, then build and launch with the VS Code task **app: build + run**. In Settings > Sound,
the sequencer must be the TuxGuitar Sequencer. Use a song of at least 8 measures of 4/4 with notes in every measure.
Open the Transport window (**Player > Transport**) and move it so that it does not overlap the score.

Each turn lasts at least a minute. Most steps can be checked within one session.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Player > Play Mode** and choose **Interleaved Practice**. Set the range to #1 to #8, "Each turn plays" **A measure**. Turn on **Interval clock**: Minutes per turn **1**, Break between turns (seconds) **15**, Session length (minutes) **3**. Press **Start**. | Turn 1 plays as usual. The score stays in view and no overlay shows. | not run |
| 2   | Wait for turn 1 to end. | As soon as the last pass ends, a dark overlay covers the main window below the menu bar: toolbars, score, track table and fretboard are all hidden. It reads **Rest**, then a very large **0:15** (or 0:14), then **Next: Measure n**. n is the measure the Transport window names after "Next:". | not run |
| 3   | Watch the countdown. | It goes down by one each second, the same as the Transport window's "Break, 0:12 left" label. | not run |
| 4   | Click anywhere on the overlay, and press **Esc**. | Nothing happens: the overlay stays and the countdown goes on. | not run |
| 5   | Drag the window's edge to resize it, then maximise and restore it. | The overlay keeps covering the whole content area at every size. The three lines stay centred and scale with the window. | not run |
| 6   | Open the **File** and **Player** menus, then close them. Look at the Transport window. | The menus open as usual. The Transport window stays visible on top, with its break label. | not run |
| 7   | Wait for the break to end. | At 0:00 the overlay disappears, the score is back, and the next turn's Count In plays. | not run |
| 8   | Wait for the next break. While it counts down, press **Space** (Pause). | The overlay disappears at once and the score shows. Nothing plays. | not run |
| 9   | Press **Space** (Play) again. | The next turn's Count In starts at once, with no overlay. That is the existing rule for Pause in a break. | not run |
| 10  | Stop. Start a new session with the same settings and wait for the first break. Press **Stop** in the Transport window. | The overlay disappears and the session ends. | not run |
| 11  | Start a session with Break between turns (seconds) **0**. | No overlay ever shows between turns. | not run |
| 12  | Start a session with "Each turn plays" **A line**, Measures per line **2**, Measures per block (Lines per block) **2**, Break 15 s. Wait for a break. | The overlay's last line reads **Next: Lines a–b**, the block the Transport window names. | not run |
| 13  | Start a session with "Each turn plays" **A beat**, Break 15 s. Wait for a break. | The overlay's last line reads **Next: Measure m beat b**. | not run |
| 14  | Start a session **without** the interval clock (Number of turns 3). | No overlay shows at any point: counted sessions have no breaks. | not run |

## Notes

- When a rest is under way is covered by `TestMidiPlayerPractice` (`aRestIsUnderWayOnlyWhileABreakCountsDown`,
  `aCountedSessionHasNoRest`). Its words are covered by `TestPracticeWording` (`aRestNamesTheNextTurnsUnitBeatOrBlock`,
  `theClockShowsMinutesAndTwoDigitSeconds`). The overlay itself has no automated test.
- The overlay has no setting. It always shows during a break that counts down.
- "Rest" and "Next: …" are in English only, like the other practice words.
