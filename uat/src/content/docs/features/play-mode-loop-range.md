---
title: Practice modes take the Loop Range
description: Interleaved Practice and Interleaved Click-Up choose their measures with Training's Loop Range, and a highlight in the editor fills it.
sidebar:
  order: 44
---

## What it tests

Commits `4999117e4` to `e5528e7e2` on `feature/play-mode-training`. In Player > Play Mode, Interleaved Practice's
"Pool from/to" and Interleaved Click-Up's "Passage from/to" are replaced by a **Loop Range** like Training Mode's
("Play from Measure" / "Play to Measure"). Each practice mode keeps its own range, separate from the player's loop. With
"A line" or "A page", the pool or passage is every line or page that the measures reach into. A highlight in the editor
fills the range when Play Mode opens.

## Setup

Check out `e5528e7e2`, then build and launch with the VS Code task **app: build + run**. In Settings > Sound, the
sequencer must be the TuxGuitar Sequencer. Open a song of at least 16 measures, with a marker on one measure (say
measure 9, "Chorus"). Start TuxGuitar fresh: the practice modes remember their last start only until it closes.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | With nothing highlighted, open **Player > Play Mode** and choose **Training Mode**. | Under Training Mode's settings is the Loop Range: "Play from Measure" and "Play to Measure" drop-downs. | not run |
| 2   | Choose **Interleaved Practice**. | No "Pool from" or "Pool to" field. Under its settings is a Loop Range that looks the same as Training's: same title, labels and drop-downs. The first list starts with "From the beginning", then #1, #2 … with "#9 (Chorus)". The second starts with "To the end". | not run |
| 3   | Choose **Interleaved Click-Up**. | No "Passage from" or "Passage to" field. A Loop Range of its own shows under its settings. | not run |
| 4   | In Interleaved Practice's range, choose Play from **#6** while Play to is **#4**. | Play to moves to #6: the end never comes before the start. The "To" list starts at #6. | not run |
| 5   | Choose Play to **To the end**, then Play from **#10**. | Play to stays **To the end**. | not run |
| 6   | Press **Cancel**. Highlight measures 5 to 10 in the score, then press **F9**. | Play Mode opens. Interleaved Practice's range and Interleaved Click-Up's range both read #5 to #10. Simple/Training's range also reads #5 to #10, as before this change. | not run |
| 7   | Choose **Interleaved Practice**, set "Each turn plays" to **A measure** and turns to 4, and press **Start**. | A session over measures 5 to 10 starts. The Transport window names measures from 5 to 10 only. | not run |
| 8   | Stop. Click in the score to clear the highlight, then press **F9**. | Play Mode opens on Interleaved Practice, its range #5 to #10 (the last start's). | not run |
| 9   | Set "Each turn plays" to **A line**, Measures per line to **4**, and the range to #5 to #10. Press **Start**. | The turns play lines 2 and 3, that is measures 5 to 12: every line the range reaches into. | not run |
| 10  | Stop and press **F9**. | Interleaved Practice's range now reads **#5 to #12**: lines 2 and 3, the pool of that start. | not run |
| 11  | Set "Each turn plays" to **A measure** and the range to #5 to #6. Look at "Measures per block". | It can go no higher than the range allows: with "No consecutive repeats" on and more than 1 turn, at most 1 here (2 measures, minus one). Set the range to #5 to #10: it can go up to 5. | not run |
| 12  | Choose **Interleaved Click-Up**. Set the range to #1 to #4, then to #1 to #2. | The steps line under its settings changes as the range does (more steps for 4 measures than for 2). | not run |
| 13  | Set Click-Up's range to #1 to #3 and press **Start**. | The click-up plays over measures 1 to 3 only, its steps as they were with Passage from 1 to 3 before this change. | not run |
| 14  | Stop and press **F9**. | Play Mode opens on Interleaved Click-Up, its range #1 to #3. Interleaved Practice's range still reads #5 to #12: each mode keeps its own. | not run |
| 15  | Choose **Simple Mode**. | Its range is the player's loop, unchanged by the practice starts (still #5 to #10 from step 6 if Play looped was ticked then, otherwise as it was). Unticked **Play looped** greys the range out, as before. | not run |
| 16  | Choose **Interleaved Practice** with "Each turn plays" **A beat**, range #3 to #3, turns 4, and press **Start**. | The turns play the beats of measure 3 only. | not run |

## Notes

- The lines or pages a range of measures reaches into, and how a last start's pool shows as measures, are covered by
  `TestPracticeGrouping` in lib. The window itself has no automated test.
- A highlight also sets the player's loop (Simple and Training) the moment Play Mode opens, even if you then press
  Cancel. It already did that before this change.
- The pool now always lies inside the song, so the refusals "The pool reaches past the song's …" and "The pool starts
  before …" no longer appear from Play Mode.
