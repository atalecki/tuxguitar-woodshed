---
title: Calibrating the recording offset
description: Calibrate measures how early or late your takes land, over a cable or a microphone, and corrects the takes you record from then on.
sidebar:
  order: 60
---

## What it tests

Branch `feature/latency-calibration`, commit `498818e08`. Some audio drivers report their delay wrong, so what you play in time
lands early or late in your takes. **Calibrate...** plays clicks, hears them come back on an input, and works out the
recording offset for those audio devices. Every combination of host API, input and output now has an offset of its own.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**, at commit `498818e08` or later. You need your audio
interface and a cable from its output (line or headphones) to an instrument or line input. In Settings > Sound, the MIDI
Port is "TuxGuitar Synthesizer".

**Protect your ears and speakers.** Take your headphones off, turn the speakers down, and turn direct monitoring off on
the interface: with a cable from output to input, direct monitoring can howl, and TuxGuitar cannot stop that.

Write down the devices and the recording offset you have in Tools > Audio Device... now. To see the offers of steps 1
and 2, the devices must never have been given an offset: close TuxGuitar and delete the lines that start with
`audio.recording-offset` and `audio.record.input-` in `%APPDATA%\tuxguitar\config\plugins\tuxguitar-audio.cfg`.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Open Tools > Recording.... | A note says these audio devices were never calibrated, with a Calibrate... button. Nothing is cut off. | not run |
| 2 | Open a tab with no audio track and press Record. | The window that asks which input to use has the same note and button. | not run |
| 3 | Press Calibrate... there, then Cancel. | The calibration window opens and closes, and the question which input to use comes back. Nothing records. Cancel it. | not run |
| 4 | Open Tools > Audio Device... and press Calibrate.... | A window explains what to connect. Measure is ready, Use is greyed out. | not run |
| 5 | Without a cable, speakers off, press Measure. | Clicks play, quiet first, then louder but never painfully loud. It says no click was heard, and Use stays greyed out. | not run |
| 6 | Connect the cable from the output to an input. Press Measure again. | It counts the clicks heard, up to 16. It then says on which input, how many ms early or late your takes were landing, and whether the delay stayed the same. No howling. | not run |
| 7 | Do step 6 with each host API you use (ASIO and WASAPI above all), choosing it in Tools > Audio Device... first. | Each measures to the end: it never says the audio device stopped. | not run |
| 8 | Press Measure again twice more. | The three results are within about 1 ms of each other, or it says the delay changed. | not run |
| 9 | Unplug the cable, then press Use. | The window closes. Recording offset shows a new number. The note is gone from the Recording window. | not run |
| 10 | Press Calibrate... again with the cable in, and measure. | It says your takes already land in time (or are less than 1 ms off). Unplug, Cancel. | not run |
| 11 | Record yourself tapping the strings along with the metronome. Open Tools > Takes... and play the take with the song. | Your taps sit on the clicks, better than before calibrating if you were off. | not run |
| 12 | Set an audio track's monitoring to Always and play. Open Calibrate... and play again, then Cancel and play again. | You hear yourself, then silence while the calibration window is open, then yourself again. | not run |
| 13 | Play the song and press Calibrate... in Tools > Audio Device.... | It tells you to stop the song, and the song plays on. | not run |
| 14 | In Tools > Audio Device... choose another output or host API, and look at Recording offset. Choose the first ones again. | It shows that combination's own offset (0 if it has none), then yours again. | not run |
| 15 | Hold a microphone near the speakers instead of the cable, and measure. | It hears the clicks on the microphone's input and finds an offset a little larger than with the cable. | not run |
| 16 | Close TuxGuitar, start it, and open Tools > Audio Device.... | The offset you used is still there. | not run |
| 17 | If you like, set the devices and the offset back to what you wrote down. | They are shown when you open the window again. | not run |

## Notes

- Since `fix/review-findings`, Cancel in Audio Device puts back the devices you had before Calibrate..., see Fixes from the
  recording and calibration review.
- With MME or DirectSound the delay may change each time the device is opened. TuxGuitar then warns, and Use keeps the
  middle of the two. An ASIO or WASAPI driver is usually steadier.
- A microphone 34 cm from the speaker adds about 1 ms: the time sound takes to get there.
- Takes and scores you already have are left as they are.
- An offset you had before this version is kept for the devices you had chosen, and then no note is shown.
- The tests cover the measuring itself on a simulated device: noise, echo, quiet or upside-down signals, clicks that
  disagree, a device that stops. They cannot cover a real driver, cable or microphone, and none was used while building.
