---
title: Finding and keeping your takes
description: The Takes window opens on a new recording, a practice session's summary has a button to it, and TuxGuitar warns before a save would leave takes out.
sidebar:
  order: 57
---

## What it tests

Branch `feature/finding-takes`, commit `e605a0c46`. After a recording the Takes window opens with the new take selected. The
summary of a practice session has an **Open Takes** button. Exporting a song with takes to a format that cannot hold
them asks first.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**. Choose your input device
in Tools > Audio Device..., and in Settings > Sound the MIDI Port "TuxGuitar Synthesizer". Plug in the guitar. Open a
short tab you can play, and work on a copy of it.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Turn off Score my takes in Tools > Recording.... Press Record, play a few measures, press Stop. | The Takes window opens. Your take is selected at the top of the list. | not run |
| 2 | Click Play Alone. | You hear what you just played. | not run |
| 3 | Leave the Takes window open and make it bigger. Record again. | The new take appears at the top, selected. The window keeps its size. | not run |
| 4 | Turn on Score my takes. Close the Takes window and record again. | The Takes window opens on the new take. When the take is scored, Score Results opens too. | not run |
| 5 | Press Record, then Stop at once, before anything is recorded. | If no take was made, the Takes window does not change or open. | not run |
| 6 | With the audio track armed, run a short Interleaved Practice session to its end. | Score Results opens on the session's summary. All of its first line and the Open Takes button are visible. | not run |
| 7 | Click Open Takes. | The Takes window shows the track you recorded on, with the takes the session kept. | not run |
| 8 | File > Export > Export as Guitar Pro 5. | "Takes would be left out" opens and says how many takes the song has. Save as .tg is the default button. | not run |
| 9 | Click Cancel. | Nothing is saved. | not run |
| 10 | Export to Guitar Pro 5 again and press Enter. Save the file. | The file chooser offers a .tg file. Opened again, the song still has its takes. | not run |
| 11 | Export to Guitar Pro 5 again and click Save without takes. Save the file. | The file chooser offers a .gp5 file. The song open in TuxGuitar still has its takes. | not run |
| 12 | Export to PDF. | No question about takes. | not run |
| 13 | Export a song without takes to Guitar Pro 5. | No question about takes. | not run |
| 14 | Record in a new song, close TuxGuitar and choose to save. | The file chooser offers a .tg file, with no question about takes. Opened again, the song has its take. | not run |

## Notes

- Steps 4 and 6 need the note detector (Score my takes offers the download).
- The question comes for formats TuxGuitar can open again as a song: Guitar Pro, MIDI and older TuxGuitar versions. It
  does not come for PDF, pictures, sound, ASCII, LilyPond or MusicXML.
- MIDI asks about the takes first, then shows its own options.
- Save, Save As and saving on closing always write a .tg file, which holds the takes.
- The tests cover which take is shown, when the question comes and what each answer saves. They do not cover the
  windows, or a real recording.
