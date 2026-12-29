---
title: Fixes from the recording and calibration review
description: Record says why it cannot start, asks for the input once per device, and Cancel after Calibrate puts your audio devices back.
sidebar:
  order: 61
---

## What it tests

Branch `fix/review-findings`, commit `8a9a19f18`. Without an audio device, Record tells you to choose one instead of being
greyed out. Each input device is asked about once. Cancel in Audio Device undoes what Calibrate... opened. Measure again
works after the audio interface was unplugged.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**, at commit `8a9a19f18` or later.
In Settings > Sound, the MIDI Port is "TuxGuitar Synthesizer". Write down what Tools > Audio Device... shows, so you can
set it back at the end. Steps 7 to 9 need your audio interface, and step 9 a cable from its output to an input. Take your
headphones off and turn the speakers down before you measure.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | With no ASIO device connected, choose Host API ASIO and both devices on (default) in Tools > Audio Device..., and click OK. Close the message. Look at the Record button and at Tools > Record. | Neither is greyed out. | not run |
| 2 | Open a tab with no audio track and press Record. | Nothing records and no track is added. The line under the fretboard reads "Choose an audio device to record". | not run |
| 3 | Open Tools > Recording.... | It says there is no audio device. Its Record button is not greyed out, and pressing it gives the same line. | not run |
| 4 | Start Interleaved Practice. | The Record button is greyed out until the session ends. | not run |
| 5 | Choose devices that work and click OK. Then open Tools > Audio Device... again, choose another output, type 500 as Recording offset, and press Calibrate.... Cancel the calibration window. | The output and the 500 are still on the form. The top line names the other output. | not run |
| 6 | Press Cancel, then open Tools > Audio Device... again. | The devices and the recording offset are the ones you had before step 5. The song plays through them. | not run |
| 7 | Press Record on a tab with no audio track and choose input 2. Stop. Undo the added track. In Tools > Audio Device... choose another input device with two inputs, press Record and choose input 1. Go back to the first device and press Record on a tab with no audio track. | The first device does not ask again, and records from input 2. | not run |
| 8 | While something records, look under the tool bar, and at Tools > Recording.... | Each meter is as high as before, moves as you play, and lights its lamp when the input clips. A click on it resets the lamp. | not run |
| 9 | With the cable connected, press Calibrate..., then Measure. Unplug the interface while the clicks count up. Plug it in again and press Measure again. | It first says the audio device stopped. Measure again then measures to the end, or says again that the device stopped if Windows needs longer to find it. TuxGuitar still plays after you close the window. | not run |
| 10 | Set back what you wrote down in Setup and click OK. | The top line names your usual device. | not run |

## Notes

- An offset you accept with Use is kept for its devices, even when you then press Cancel in Audio Device.
- A recording offset from an older TuxGuitar no longer replaces one you calibrated later. It is dropped once you choose
  other devices. The tests cover this.
- When the song already has an audio track, Record uses that track's input and asks nothing. That is intended.
- If PortAudio does not find an interface that was plugged in again, restarting TuxGuitar does.
