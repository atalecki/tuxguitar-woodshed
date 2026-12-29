---
title: Seeing that it records
description: While recording, a red REC light with the time, the track and its input meter shows under the tool bar, and warns when no sound comes in.
sidebar:
  order: 56
---

## What it tests

Branch `feature/recording-light`, commit `67cd243b8`. While anything records, a row under the tool bar shows a red light,
the time, each armed track and its input meter. It warns when the input is silent, and keeps recording.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**. Choose your input device
in Tools > Audio Device..., and in Settings > Sound the MIDI Port "TuxGuitar Synthesizer". Plug in the guitar. Open a
tab that has notes in its first measure and rests in some later measures.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Look under the tool bar while nothing records. | There is no extra row. | not run |
| 2 | Press Record and play along. | A row appears under the tool bar: a red light, "REC" and the time, the audio track's name, and a meter that moves with your guitar. | not run |
| 3 | Press Stop. | The row disappears, and the tab moves back up. | not run |
| 4 | Turn the count-in on and press Record. | The time stays at 0:00 during the count-in, then runs. Stop. | not run |
| 5 | Turn the guitar's volume to zero, press Record and wait. | About 3 seconds after the first note was due, the row says "No sound from input 1" (or your input), what to check, and "Still recording". | not run |
| 6 | Without stopping, turn the volume up and play. | The warning goes at once. The song never stopped. | not run |
| 7 | Stop playing for more than 3 seconds, then press Stop. | The warning does not come back. | not run |
| 8 | Click a measure of rests that has notes after it. With the guitar silent, press Record. | No warning during the rests. It comes about 3 seconds after the next note is due. Stop. | not run |
| 9 | Hide the tool bar in the View menu, press Record, then Stop. Show the tool bar again. | The row shows while recording, at the top of the window. | not run |
| 10 | With a track armed, start Interleaved Practice and play. | The row shows for the whole session. In a break, the rest screen covers it. | not run |
| 11 | Stop the session. | The row disappears. | not run |
| 12 | Drag the window narrow while recording with the guitar silent. | The light and the time stay visible. Hovering the warning shows all of it. | not run |

## Notes

- Steps 10 and 11 need the note detector, as before (Score my takes in the Recording window offers the download).
- With several tab tracks, the tab you are on when the recording starts decides when the first note is due.
- Sound means louder than about -48 dBFS, so a loud hum counts as sound and hides the warning.
- During a practice session the time runs on through breaks and pauses.
- The tests cover the time, when the warning comes and goes, and which inputs it names. They cannot check how the row
  looks or how the meter follows your guitar.
