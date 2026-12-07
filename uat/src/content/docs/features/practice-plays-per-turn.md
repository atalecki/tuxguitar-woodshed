---
title: Interleaved Practice, plays per turn
description: Each turn plays its section so many times in a row before the next turn jumps to another.
sidebar:
  order: 51
---

## What it tests

Commits `ec822909a` to `de9e47d1a` on `feature/practice-marked-sections`. Interleaved Practice has a new field,
**Plays per turn** (1 to 99, 1 until changed), right under Number of turns. A turn plays its section (measure, line,
page, beat, block or marked section) that many times back to back, then the next turn chooses another. A turn is its
plays together: 10 turns of 3 plays sound 30 plays, and "No consecutive repeats" keeps two turns in a row from choosing
the same section. Between the plays there is no Count In unless **Count In before every loop** is ticked; that box can
now be ticked when Plays per turn is above 1, not only with the interval clock. The Transport window says which play
is sounding: "Turn 4 of 10: Line 3 (play 2 of 3)". With the interval clock on, the field is greyed out: the turn's
minutes decide how often it loops.

## Setup

Close any running TuxGuitar first. Check out the last commit above, then build and launch with the VS Code task
**app: build + run**. In Settings > Sound, the sequencer must be the TuxGuitar Sequencer.

Open any song of at least 8 measures. The licks file from the marked-sections page works well (choose **A marked
section**); the steps below use measures so they work with any song. Open the Transport window (**Player > Transport**)
to see the turn label.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Transport > Interleaved Practice**. | **Plays per turn** is under Number of turns and shows 1. "Count In before every loop" is greyed out. | not run |
| 2   | Try to type 0 in Plays per turn, then 150. | The field will not go below 1 or above 99. | not run |
| 3   | Set Plays per turn to 3. | "Count In before every loop" can now be ticked (with "Count In before each turn" on). | not run |
| 4   | Untick "Count In before each turn". | "Count In before every loop" is greyed out again. Tick "Count In before each turn" back on. | not run |
| 5   | Tick **Interval clock**. | Plays per turn and Number of turns are greyed out; the clock's fields are usable. Untick the clock again. | not run |
| 6   | Choose measures over measures 1 to 8, 3 turns, Plays per turn 3, "Count In before every loop" off. Start. | A Count In, then one measure three times back to back with no gap, then a Count In and a different measure three times, and so on: 3 turns in all, then the player stops by itself. | not run |
| 7   | Watch the Transport window during step 6. | It reads "Turn 1 of 3: Measure N (play 1 of 3)", then "(play 2 of 3)", "(play 3 of 3)", then "Turn 2 of 3: …(play 1 of 3)". | not run |
| 8   | Watch which measures turns 1, 2 and 3 play. | No turn plays the same measure as the turn just before it. | not run |
| 9   | Open the dialog again. | Plays per turn still shows 3. | not run |
| 10  | Tick "Count In before every loop" and start again. | Every one of the three plays of a turn starts with its own Count In. | not run |
| 11  | Set Plays per turn back to 1 and start. | Each turn plays its measure once, and the label reads "Turn 1 of 3: Measure N" with no "(play …)". | not run |
| 12  | Set Plays per turn to 2, press Pause during a turn's second play, then Play. | The session goes on: the paused play sounds again from a Count In, then the next turn follows. | not run |

## Notes

- Already covered by tests: how many plays a turn sounds, back to back and on the beat; a Count In before the first
  play only or before every play; no two turns in a row on the same unit; the interval clock ignoring plays per turn;
  below 1 refused; the live label's turn and play numbers. These steps check the dialog and what you see and hear.
- Step 12: the label during the replayed play may count it as play 1 again. That is not covered by a test; report what
  you see.
