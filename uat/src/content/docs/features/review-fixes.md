---
title: Fixes from the recording and calibration review
description: Record says why it cannot start, asks for the input once per device, Cancel after Calibrate puts your audio devices back, and OK in Audio Device keeps what you selected.
sidebar:
  order: 61
---

## What it tests

Branch `fix/review-findings`, commit `8a9a19f18`. Without an audio device, Record tells you to choose one instead of being
greyed out. Each input device is asked about once. Cancel in Audio Device undoes what Calibrate... opened. Measure again
works after the audio interface was unplugged.

Steps 10 to 15 test branch `fix/audio-device-ok`, commit `f4a38033c`. OK in Audio Device keeps and opens what you selected again,
also with a kept device unplugged, and an offset you accept with Use is the one OK keeps.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**, at commit `f4a38033c` or later.
In Settings > Sound, the MIDI Port is "TuxGuitar Synthesizer". Write down what Tools > Audio Device... shows, so you can
set it back at the end. Steps 7 to 9 and 12 to 15 need your audio interface, and steps 9, 12, 13 and 14 a cable from its output
to an input. Take your headphones off and turn the speakers down before you measure.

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
| 10 | In Tools > Audio Device... choose another output and write down the Recording offset it has. Choose another number of input channels, type 500 as Recording offset, and click OK. Open the window again. | The window closed without an error. The top line names the output you chose, and the output, the channels and the 500 are on the form. | not run |
| 11 | Close TuxGuitar, start it, and open Tools > Audio Device.... | The same devices, channels and 500 are there, and the top line names that output. | not run |
| 12 | Choose your interface, connect the cable, press Calibrate... and Measure, unplug the cable and press Use. Write down the offset shown and click OK. | Opened again, the window shows the interface and that offset. | not run |
| 13 | Type 300 as Recording offset, connect the cable, and press Calibrate... and Measure. Unplug the cable and press Use. | The offset just measured replaces the 300. After OK and opening the window again it is still that one. | not run |
| 14 | Type 300 again, connect the cable, and press Calibrate... and Measure. Unplug the cable and press Cancel in the calibration window. | The field still shows 300. Press Cancel here too: opened again, the window shows the offset of step 13. | not run |
| 15 | With the interface chosen and kept, close TuxGuitar, unplug the interface and start TuxGuitar. Open Tools > Audio Device.... Click OK. | The lists of the missing device are blank. The window closes without an error, and TuxGuitar plays through the default device, or a message says why it cannot. | not run |
| 16 | Plug the interface in and start TuxGuitar again. Choose the output of step 10, type the offset you wrote down there and click OK. Then set back what you wrote down in Setup and click OK. | The top line names your usual device. | not run |

## Notes

- An offset you accept with Use is kept for its devices, even when you then press Cancel in Audio Device.
- When you click OK while a kept device is unplugged, TuxGuitar keeps (default) in its place and forgets the device's name.
  Its recording offset is not lost: choose the device again and it is back.
- A recording offset from an older TuxGuitar no longer replaces one you calibrated later. It is dropped once you choose
  other devices. The tests cover this.
- When the song already has an audio track, Record uses that track's input and asks nothing. That is intended.
- If PortAudio does not find an interface that was plugged in again, restarting TuxGuitar does.
