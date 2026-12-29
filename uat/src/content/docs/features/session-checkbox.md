---
title: Recording a practice session
description: Play Mode has a Record and score this session box for Interleaved Practice and Interleaved Click-Up; Start sets up what is missing.
sidebar:
  order: 58
---

## What it tests

Branch `feature/session-checkbox`, commit `bf7a47b0e`. A practice session is recorded and scored only when you tick
**Record and score this session** in Play Mode. You no longer arm a track first: Start does it, and offers the note
detector's download when it is not installed.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**. Choose your input device
in Tools > Audio Device..., and in Settings > Sound the MIDI Port "TuxGuitar Synthesizer". Plug in the guitar. Open a
short tab with one guitar track and no audio track, and work on a copy of it. The note detector is installed (Score my
takes offers the download).

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Open Player > Play Mode. Choose each of the four modes in turn. | The Record and score this session box shows for Interleaved Practice and Interleaved Click-Up only. It is not ticked. | not run |
| 2 | Choose Interleaved Practice, a measure per turn, measures 1 to 2, 2 turns. Leave the box empty and press Start. | The session plays as before. Nothing is recorded, no track is added, and no summary opens at the end. | not run |
| 3 | Open Play Mode again, tick the box and press Start. | If your device has several inputs and you never chose one, TuxGuitar asks which to record from. Then an audio track is added and armed, and the session starts by itself. | not run |
| 4 | Play along to the end. | From turn 2 on, the turn label shows your last score. At the end Score Results opens on the session's summary. | not run |
| 5 | Open Play Mode. | The box is still ticked. | not run |
| 6 | Close TuxGuitar and start it again. Open Play Mode and choose Interleaved Click-Up. | The box is still ticked. | not run |
| 7 | Tick Adapt to my scores. Then clear the Record and score this session box. | Adapt to my scores is cleared and greyed out, with the two fields under it. Tick the box again: Adapt to my scores can be ticked again. | not run |
| 8 | Disarm the audio track (Tools > Arm / Disarm Track). Start a session with the box ticked. | No second audio track is added: the one you have is armed, and the session records. | not run |
| 9 | Leave the track armed. Clear the box and start a session. | Nothing is recorded, and no summary opens. | not run |
| 10 | Add a second guitar track. Start a session with the box ticked. | TuxGuitar asks which track to score against. Choose one: the session starts. | not run |
| 11 | Start again and cancel that question. | Nothing starts. | not run |
| 12 | Set the MIDI Port to another port and start with the box ticked. Set it back afterwards. | An error message says to choose the TuxGuitar Synthesizer as the MIDI Port to record. Nothing starts. | not run |
| 13 | Close TuxGuitar. Rename the folder `%APPDATA%\tuxguitar\note-detector` to `note-detector-off`. Start TuxGuitar, open the song and start a session with the box ticked. | TuxGuitar offers to download the note detector. | not run |
| 14 | Click Cancel. | Nothing starts. | not run |
| 15 | Start again and accept the download. | The download shows its progress. When it ends, the session starts by itself. Score my takes in Tools > Recording... is as you left it. | not run |

## Notes

- After step 15 delete the `note-detector-off` folder.
- The audio track Start adds stays in the song, even when the session keeps no take. Undo removes the session's takes
  first, then the track.
- Older pages say to arm a track before Start. From this commit on, tick the box instead.
- The tests cover when a session records, what Start sets up and every refusal. They do not cover the windows, a real
  recording or a real download.
