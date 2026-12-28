---
title: Interleaved Practice of marked sections (licks)
description: In a song of licks, each under its own marker, Interleaved Practice jumps between the licks in a random order, each played at its own length.
sidebar:
  order: 50
---

## What it tests

Commits `100fa5a44` to `7c78378c5` on `feature/practice-marked-sections`. Interleaved Practice has a fifth choice
under "Each turn plays": **A marked section**. A marked section runs from a marker's measure to the measure before the
next marker (the last one to the song's end), so sections are as long as they are written: 2 measures, 13 measures,
any mix. A turn plays one section whole, chosen at random like lines and pages are, and is named by its marker's title.

## Setup

Check out the last commit above, then build and launch with the VS Code task **app: build + run**. In Settings > Sound,
the sequencer must be the TuxGuitar Sequencer.

Open a song that is a collection of licks with a marker on the first measure of each. The steps below use
`Anthony Stauffer - Licks 1-50 compiled.gp5`: 239 measures, 50 markers, "Lick #1: Starting Blocks" on measure 1 to
"Lick #50: Icarus" on measure 233. Its licks are 2 measures long up to lick 13, then 3 to 13 measures. Any song with
markers works; the names and measure numbers will differ.

Open the Transport window (**Player > Transport**) to see the turn label.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Player > Play Mode** and choose **Interleaved Practice**. Open the "Each turn plays" list. | It lists A measure, A line, A page, A beat and **A marked section**. | not run |
| 2   | Choose **A marked section**. | The field under it is labelled **Sections per block** and shows 1. "Measures per line" and "Lines per page" are greyed out. | not run |
| 3   | Set the Loop Range to **From the beginning** and **To the end**, Number of turns **6**. Press **Start**. | After a Count In, a lick plays from its first measure to its last and stops there. The Transport window reads **Turn 1 of 6: Lick #n: name**, with the title of the lick's marker. | not run |
| 4   | Let the 6 turns play. | Each turn plays one whole lick after its own Count In, a short one (2 measures) as readily as a long one. No lick plays twice in a row. The licks come in no particular order. The player stops by itself after turn 6. | not run |
| 5   | Watch a turn of a lick in 12/8 (licks 1 to 14) and one in 4/4 (licks 15 to 42). | The Count In has as many clicks as the lick's own time signature and is at the lick's own tempo. | not run |
| 6   | Open Play Mode again. Set the Loop Range from **#27 (Lick #14: Them Changes)** to **#33**. Number of turns **4**. Press **Start**. | Only two licks ever play: Lick #14 (measures 27 to 31) and Lick #15 (measures 32 to 36), each whole, although measure 33 lies inside Lick #15. They alternate. | not run |
| 7   | Open Play Mode again. With the same Loop Range, look at **Sections per block**. | It cannot go above 1 (two licks in the pool, and a single block of both would repeat). | not run |
| 8   | Set the Loop Range to **From the beginning** / **To the end**, Sections per block **2**, Number of turns **4**. Press **Start**. | Each turn plays two neighbouring licks in a row without a gap. The Transport window reads **Turn 1 of 4: Lick #a: … to Lick #b: …**. | not run |
| 9   | Set Sections per block back to **1**. Turn on **Interval clock**: Minutes per turn **1**, Break between turns (seconds) **15**, Session length (minutes) **3**. Press **Start**. | A turn loops one lick for about a minute. In the break, the overlay over the main window reads **Rest**, the countdown, and **Next: Lick #n: name**. | not run |
| 10  | Stop. Put the caret in measure 2 (Lick #1) and set **Composition > Difficulty** to **3x**. Open Play Mode: interval clock off, Loop Range **#1** to **#8** (licks 1 to 4), Number of turns **12**. Press **Start**. | Lick #1 plays in 6 of the 12 turns, every other turn, and licks 2 to 4 twice each. | not run |
| 11  | During a session, add a marker in the middle of a lick (**Marker > Add Marker**). | The session goes on. The licks stay as they were when the session started; the new marker counts from the next start. | not run |
| 12  | Stop. Open a song that has no marker, then open Play Mode > Interleaved Practice and the "Each turn plays" list. | **A marked section** is not in the list. If the last session used it, the list shows **A measure**. | not run |
| 13  | Open a song whose first marker is on a later measure, such as measure 5. Choose **A marked section**, set the Loop Range from **#1** to **#2** and press **Start**. | An error message says **The pool holds no marked section.** Nothing plays. | not run |
| 14  | Choose **Interleaved Click-Up** in Play Mode and open its unit list. | It lists a measure, a line, a page and a beat only: Click-Up does not take marked sections. | not run |

## Notes

- Which measures a section holds, the reach-into rule of the pool, the refusals, the weights and the words of the turn
  label are covered by `TestPracticeSections`, `TestPracticeGrouping`, `TestPracticeWording` and
  `TestPracticeRefusalTexts`. That each turn plays one section whole, offline and live, is covered by the "marked
  section" scenarios of `interleaved_practice.feature`. The form has no automated test.
- Measures before the first marker are in no section and never play.
- A marker without a title names its section by its measure: "#27".
- "A marked section" and "Sections per block" are in English only, like the other practice words.
