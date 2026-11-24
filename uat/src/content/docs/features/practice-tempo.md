---
title: Interleaved Practice tempo
description: Interleaved Practice plays at a tempo of its own, a percent of the written tempo or a fixed bpm, whatever the Percentage of Tempo.
sidebar:
  order: 47
---

## What it tests

Commits `6d0d5d5a0` to `1065539e9` on `feature/play-mode-training`. In
Player > Play Mode > Interleaved Practice, two new rows come right after "Measures per block":

- **Tempo given in**: "Percent of the written tempo" or "Beats per minute (bpm)", as in Interleaved Click-Up.
- **Tempo**: a whole number from 1 to 9999.

A session plays at that tempo:

- In percent, every turn plays at that percent of the written tempo.
- In bpm, each turn's first measure plays at that bpm, whatever its written tempo. A tempo change inside the turn keeps
  its proportion.
- The player's Percentage of Tempo (Simple Mode) and Training Mode no longer change a session's tempo. A session used to
  play at them.
- Choosing the other "Tempo given in" converts the value against the written tempo of the range's first measure: 80% at
  120 bpm becomes 96 bpm.

## Setup

Check out `1065539e9`, then build and launch with the VS Code task **app: build + run**. In Settings >
Sound, the sequencer must be the TuxGuitar Sequencer. Use a song of at least 12 measures of 4/4 with notes in every
measure, written at **120 bpm**, with measure 9 only changed to **90 bpm** (Composition > Tempo, applied to that measure only;
measure 10 on stays at 120). Start
TuxGuitar fresh: Play Mode remembers the last start only until it closes. Transport > Metronome on helps you hear the
tempo.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Player > Play Mode** and choose **Interleaved Practice**. | Right after "Measures per block" are **Tempo given in** ("Percent of the written tempo") and **Tempo** (100). | not run |
| 2   | Try to type 0 in Tempo, then a number above 9999. | The field stays between 1 and 9999. | not run |
| 3   | Set the range to #1 to #4, "Each turn plays" **A measure**, 4 turns, Tempo **50**, and press **Start**. | Each measure plays at half speed: the Metronome clicks at 60 bpm, the Count In too. | not run |
| 4   | Stop. Choose **Simple Mode**, set Percentage of Tempo to **150**, press OK. Press **F9**, choose Interleaved Practice (still 50%) and press **Start**. | The session still plays at half speed (60 bpm), not at 150%. | not run |
| 5   | Stop. Press **F9**, choose **Simple Mode** and set its Percentage of Tempo back to 100, press OK. Press **F9**, choose **Training Mode** from 50% and press OK. Press **F9** again, choose Interleaved Practice, Tempo **100** (percent), and **Start**. | The session plays at the written 120 bpm, not at Training Mode's 50%. | not run |
| 6   | Stop. Press **F9**, choose Interleaved Practice, Tempo **80** in percent, range #1 to #4. Choose **Beats per minute (bpm)** in "Tempo given in". | Tempo now reads **96** (80% of measure 1's 120 bpm). Choose percent again: it reads **80**. | not run |
| 7   | Choose bpm and set Tempo **60**. Set the range to **#8 to #9**, "Each turn plays" **A measure**, 4 turns, and **Start**. | Every turn plays at 60 bpm: measure 8 (written 120) at half speed, measure 9 (written 90) at two thirds. The Metronome clicks at 60 bpm in both. | not run |
| 8   | Stop. Press **F9**. | Play Mode opens on Interleaved Practice with "Beats per minute (bpm)" and 60. | not run |
| 9   | Set "Each turn plays" **A line**, Measures per line **2**, range #7 to #10, Tempo 60 bpm, 2 turns, and **Start**. | Line 4 (measures 7 and 8, both written at 120) plays at 60 bpm throughout. Line 5 starts at 60 bpm on measure 9 (written 90); measure 10 (written 120) then plays at 80 bpm, keeping its proportion to measure 9. | not run |
| 10  | Choose **Interleaved Click-Up**. | Its "Tempo given in" works as before: choosing bpm gives its ladder anew in bpm. | not run |

## Notes

- How a session's tempo is worked out is covered by `TestTempoMode`, `TestPracticeSchedule` and `TestPracticeSession`
  in lib. The spec scenarios "The session's tempo" are in
  `common/TuxGuitar-audio/src/test/resources/features/practice/interleaved_practice.feature`. The window itself has no
  automated test.
- Changing the tempo while a session plays does nothing until the next Start.
