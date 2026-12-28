---
title: Record without setup
description: Record, beside Play, adds and arms an audio track when there is none, asks once which input your instrument is on, and leaves the tab in view.
sidebar:
  order: 55
---

## What it tests

Branch `feature/record-without-setup`, commit `90f25f87d`. Record can be pressed on any song: it arms the song's audio
track, or adds one, then records. The first time, it asks which input to record from. A Record button sits beside Play:
red while recording, and pressing it again stops.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**. In Tools > Audio
Device..., choose an input device with at least two inputs (such as the Scarlett Solo). In Settings > Sound, the MIDI
Port is "TuxGuitar Synthesizer". The tool bar is the default one. Plug in the guitar.

To be asked for the input again, close TuxGuitar and delete the two lines that start with `audio.record.input-` in
`%APPDATA%\tuxguitar\config\plugins\tuxguitar-audio.cfg`.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Open a tab with no audio track. Look at the tool bar. | A round Record button is right after Play, in the colour of the other buttons, not greyed out. | not run |
| 2 | Click a measure of the tab, then press the Record button. | A window titled "Record" names the input device and shows a row per input, each with a meter. Nothing records yet. | not run |
| 3 | Play the guitar. | Only the meter of the input the guitar is on moves. | not run |
| 4 | Press Cancel. | Nothing records, and no track was added. | not run |
| 5 | Press Record again, choose the input whose meter moves, press Record in the window. | The song plays from the measure you clicked, after the count-in if it is on. An audio track is added to the track list. The tab you were on stays in view. The button turns red. | not run |
| 6 | Hover the red button, then press it. | The tooltip reads "Stop recording". The recording stops, and the button goes back to its usual colour. | not run |
| 7 | Open Tools > Takes... and press Play Alone. | Your take is there, and you hear what you played. | not run |
| 8 | Close Takes. Press Undo once, then once more. | The first undo removes the take, the second the audio track. | not run |
| 9 | Press Record. | It records at once, with no question, on a new audio track. Stop. | not run |
| 10 | Close TuxGuitar, start it, open another tab with no audio track and press Record. | It records at once, with no question. Stop. | not run |
| 11 | In a song with two audio tracks and none armed, where you recorded on the second last, press Record, play, stop. | The new take is on the second audio track. | not run |
| 12 | In a tab with no audio track, press Record and press Stop at once, during the count-in. | No audio track is left behind. | not run |
| 13 | Start Interleaved Practice with no track armed. | The Record button is greyed out until the session ends. | not run |
| 14 | In the Recording window, change the scoring preset. Close TuxGuitar, start it, and look at Tools > Audio Device.... | The devices are still the ones you chose. | not run |

## Notes

- Until the "Record and score this session" checkbox exists, a practice session still records whenever a track is
  armed, and Record leaves its track armed. Tools > Arm / Disarm Track disarms it.
- The REC light with the time, and opening Takes after a recording, come in later slices.
- A tool bar you saved under a name of your own does not get the button by itself: add it in the tool bar settings.
- The tests cover which track is armed, when the question is asked, what is remembered, and that a recording without a
  take leaves no track. They cannot check what the window and the button look like.
- This replaces steps 1 and 2 of **Record says why it is refused**: Record no longer asks you to arm a track.
