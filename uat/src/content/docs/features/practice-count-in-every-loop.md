---
title: Count In before every loop
description: Interleaved Practice's Count In before every loop of a timed turn sits right under "Count In before each turn".
sidebar:
  order: 45
---

## What it tests

Commit `e7852237b` on `feature/play-mode-training`. In Player > Play Mode > Interleaved Practice, the option that puts
a Count In before every loop of a timed turn was called "Count In before every pass" and sat in the last row, under
the clock fields. It is now **"Count In before every loop"**, right under "Count In before each turn". It still works
only with the interval clock on, since only a timed turn loops its block. Without the clock a turn plays its block
once, and "Count In before each turn" counts in before it. Interleaved Click-Up keeps "Count In before every pass",
which goes with its "Passes per step".

## Setup

Check out `e7852237b`, then build and launch with the VS Code task **app: build + run**. In Settings > Sound, the
sequencer must be the TuxGuitar Sequencer. Open a song of at least 4 measures in 4/4. Transport > Count In off.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Player > Play Mode** and choose **Interleaved Practice**. | Under "Count In before each turn" comes **"Count In before every loop"**, then "Interval clock". No "Count In before every pass" anywhere in its settings. With "Interval clock" unticked, "Count In before every loop" is greyed out. | not run |
| 2   | Tick **Interval clock**. | "Count In before every loop" is enabled, and so are Minutes per turn, Break between turns and Session length. Number of turns greys out. | not run |
| 3   | Untick **Count In before each turn**, then tick it again. | Unticked, "Count In before every loop" greys out and keeps its tick. Ticked again, it is enabled. | not run |
| 4   | With the clock on, set "Each turn plays" to **A measure**, the range to #1 to #4, Minutes per turn **1**, Session length **1**. Tick **Count In before every loop**. Press **Start**. | Each time the measure comes round, a Count In comes first: Count In, measure, Count In, measure… for about a minute. | not run |
| 5   | Stop. Press **F9**, untick **Count In before every loop**, and press **Start**. | One Count In at the start of the turn, then the measure over and over, back to back, with no Count In between. | not run |
| 6   | Stop. Press **F9**. | Play Mode opens on Interleaved Practice with "Count In before every loop" as you left it (unticked). | not run |
| 7   | Choose **Interleaved Click-Up**. | Its option still reads "Count In before every pass", right under "Count In before each step". | not run |

## Notes

- The playing behind steps 4 and 5 is covered by the interval clock scenarios of
  `common/TuxGuitar-audio/src/test/resources/features/practice/interleaved_practice.feature`. The window itself has no
  automated test.
