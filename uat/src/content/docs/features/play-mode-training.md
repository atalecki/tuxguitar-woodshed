---
title: Play Mode holds the practice modes
description: Interleaved Practice and Interleaved Click-Up move from the Player menu into Play Mode, beside Simple Mode and Training Mode.
sidebar:
  order: 43
---

## What it tests

Commits `ec4b79674` to `725cc0ddc` on `feature/play-mode-training`. Player > Play Mode now offers four modes: Simple
Mode, Training Mode, Interleaved Practice and Interleaved Click-Up. Only the chosen mode's settings show. Simple and
Training are set with **OK** as before. For the two practice modes the button reads **Start** and starts the session
at once. Play Mode opens on the mode last started. The Player menu no longer has its own Interleaved Practice and
Interleaved Click-Up items.

## Setup

Check out `725cc0ddc`, then build and launch with the VS Code task **app: build + run**. In Settings > Sound, the
sequencer must be the TuxGuitar Sequencer (the practice modes need it). Open a song of at least 8 measures. Start
TuxGuitar fresh: Play Mode remembers the mode last started only until TuxGuitar closes.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open the **Player** menu. | It lists Play Mode, Repeat Step and Previous Step, but no Interleaved Practice or Interleaved Click-Up item. | not run |
| 2   | Choose **Player > Play Mode**. | The Play Mode window has four radios: Simple Mode, Training Mode, Interleaved Practice, Interleaved Click-Up. Simple Mode is chosen, unless the song was saved in Training Mode, in which case Training Mode is chosen. | not run |
| 3   | Choose **Simple Mode**. | Only the Simple Mode settings show (Percentage of Tempo, Play looped), then the Loop Range. The button reads **OK**. The window fits them, with no empty space. | not run |
| 4   | Choose **Training Mode**. | Only the Training Mode settings show (tempo from, to, increment), then the Loop Range, enabled. The button reads **OK**. | not run |
| 5   | Choose **Interleaved Practice**. | Only the Interleaved Practice settings show: the same fields as the old Interleaved Practice window, from "Each turn plays" to "Count In before every pass". No Loop Range. The button reads **Start**. The window grows to fit. | not run |
| 6   | Choose **Interleaved Click-Up**. | Only the Interleaved Click-Up settings show: the same fields as the old Interleaved Click-Up window, ending with the steps line ("9 steps", say). No Loop Range. The button reads **Start**. | not run |
| 7   | Choose **Simple Mode** again. | The window shrinks back to step 3's size. | not run |
| 8   | Choose **Interleaved Practice**, set the pool to measures 2 to 5 and the turns to 4, and press **Enter**. | The window closes, a Count In plays, and an interleaved practice session starts. The Transport window shows the turn ("Turn 1 of 4: ..."). | not run |
| 9   | Stop, then open **Player > Play Mode** again (or press **F9**). | It opens on **Interleaved Practice**, with pool 2 to 5 and 4 turns. | not run |
| 10  | Choose **Interleaved Click-Up**, set the passage to measures 1 to 3, and press **Start**. | The click-up starts: a Count In at the start tempo, then measure 3 alone. | not run |
| 11  | Stop, then press **F9**. | Play Mode opens on **Interleaved Click-Up**, passage 1 to 3. | not run |
| 12  | Choose **Interleaved Practice**, set the pool to measures 3 to 3 and the turns to 4, keep **No consecutive repeats** ticked and the interval clock off, and press **Start**. | The window closes and the app's error message says why the session was refused (measure 3 would come twice in a row). | not run |
| 13  | Press **F9**. | Play Mode opens on Interleaved Practice with the refused settings, ready to correct. | not run |
| 14  | Choose **Simple Mode**, tick **Play looped**, set Play from Measure 2 to measure 4, and press **OK**. | The window closes. Play plays measures 2 to 4 in a loop, as before. | not run |
| 15  | Stop, then press **F9**. | Play Mode opens on **Simple Mode** (not on the practice mode started earlier), Play looped ticked, loop 2 to 4. | not run |
| 16  | Choose **Training Mode** and set the first tempo to 110, above the 100 it goes to. | The fields turn red and **OK** greys out, as before. | not run |
| 17  | With those values, choose **Interleaved Click-Up**. | **Start** is enabled: Training's check does not hold it back. Press **Cancel**. | not run |
| 18  | Click the **Play Mode** button on the toolbar (or in the Transport window). | The same Play Mode window opens. | not run |
| 19  | Close TuxGuitar, launch it again, and open the same song, then press **F9**. | Play Mode opens on Simple Mode (or Training Mode if the song is in it), since the memory of the last start lasts only until TuxGuitar closes. | not run |

## Notes

- Opening the window, switching between the four modes (steps 2 to 7), starting a click-up and reopening on it
  (steps 10 and 11), and the Player menu (step 1) were run once on `725cc0ddc` while building it. The rest is only
  checked here.
- Which mode the window opens on is covered by `TestTransportModeChoice` in editor-utils. The window itself has no
  automated test.
- Shortcuts a user assigned to "Interleaved Practice" or "Interleaved Click-Up" still work: they open Play Mode on that
  mode.
- With Simple Mode chosen and Training Mode's tempo fields invalid, **OK** stays greyed out. That was already so
  before this change.
