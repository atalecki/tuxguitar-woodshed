---
title: OK in Audio Device
description: OK in Audio Device keeps and opens what you selected, also with a kept device unplugged, and keeps the offset you accepted with Use.
sidebar:
  order: 62
---

## What it tests

Branch `fix/audio-device-ok`, commit `da7b02407`. OK in Audio Device keeps and opens what you selected again, also with a kept
device unplugged, and an offset you accept with Use is the one OK keeps.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**, at commit `da7b02407` or later;
steps 10 to 12 need branch `feature/play-along-calibration`, commit `7ecbed801` or later.
In Settings > Sound, the MIDI Port is "TuxGuitar Synthesizer". Write down all that Tools > Audio Device... shows: Host API,
input, output, input channels and Recording offset. You set them back in the last step. Steps 4 to 12 need your audio
interface, and steps 4, 6 and 8 a cable from its output to an input. Take your headphones off and turn the speakers down
before you measure.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | In Tools > Audio Device... choose another output. Write down the Recording offset it now shows. Choose another number of input channels, type 500 as Recording offset, and click OK. Open the window again. | The window closed without an error. The top line names the output you chose, and the output, the channels and the 500 are on the form. | not run |
| 2 | Close TuxGuitar, start it, and open Tools > Audio Device.... | The same devices, channels and 500 are there, and the top line names that output. | not run |
| 3 | Without changing the devices, type the Recording offset you wrote down in step 1 and click OK. Open the window again. | The offset you typed is there instead of the 500. | not run |
| 4 | Choose your interface, connect the cable, and press Calibrate... and Measure. Unplug the cable and press Use. Write down the offset. | The Recording offset field shows the offset just measured. | not run |
| 5 | Click OK, then open the window again. | It shows the interface and the offset of step 4. | not run |
| 6 | Type 300 as Recording offset, connect the cable, and press Calibrate... and Measure. Unplug the cable and press Use. Write down the offset. | The offset just measured replaces the 300. | not run |
| 7 | Click OK, then open the window again. | It shows the offset of step 6. | not run |
| 8 | Type 300 again, connect the cable, and press Calibrate... and Measure. Unplug the cable and press Cancel in the calibration window. | The field still shows 300. | not run |
| 9 | Press Cancel in Audio Device too, then open the window again. | It shows the offset of step 6. | not run |
| 10 | Press Cancel. Close TuxGuitar, unplug the interface and start TuxGuitar. Open Tools > Audio Device.... | The lists show the name of the missing device followed by (not connected). | not run |
| 11 | Click OK, then play a song. | The window closes without an error. The song plays through the default device, or a message said why it cannot. Audio Device still shows the interface as not connected. | not run |
| 12 | Close TuxGuitar, plug the interface in and start TuxGuitar again. Open Tools > Audio Device.... The interface is selected, no longer as not connected. Choose the Host API, input, output and input channels you wrote down in Setup. Type the Recording offset you wrote down there and click OK. Open the window again. | The top line names your usual device, and the form shows all you wrote down. | not run |

## Notes

- Known, not to report: while a kept device is unplugged, the Recording offset shown is that of the default device
  standing in for it. The offset kept for the device is back once it is connected.
- Known, not to report: after step 3 the devices of step 1 count as having an offset, even if it is 0, so TuxGuitar no
  longer calls them "not calibrated".
- Windows (MME) cuts long device names, sometimes at a space. OK then switched to the default device. That needs a device
  with such a name, so the tests cover it.
