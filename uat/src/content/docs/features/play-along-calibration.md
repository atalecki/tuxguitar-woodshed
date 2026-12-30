---
title: Calibrating by playing along
description: Calibrate an amplifier whose input carries only the guitar, by hitting the strings along with clicks.
sidebar:
  order: 64
---

## What it tests

Branch `feature/play-along-calibration`, commit `9eeb6ea0f`. An amplifier connected by USB, such as a Spark Mini, delivers
your guitar and nothing else, so TuxGuitar can never hear its own clicks on it. Calibrate can now measure while you hit
the strings along with the clicks. The cable and microphone method is still there.

## Setup

You need a USB amplifier with your guitar plugged into it. Close any running TuxGuitar, then build and launch with the
VS Code task **app: build + run**, at commit `9eeb6ea0f` or later. Connect the amplifier and turn it on. In
Tools > Audio Device... choose its input and its speakers (for a Spark Mini: "Line (Spark MINI USB)" and "Speakers (Spark MINI USB)"),
and write down the Recording offset shown.

**Do not run a cable from the amplifier's output to its own guitar jack.** It can howl.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | In Tools > Audio Device... press Calibrate.... | Two choices stand at the top: Cable or microphone, and Play along on my guitar. Unless you pressed Use after playing along on these devices before, the first is chosen. | not run |
| 2 | Choose Play along on my guitar. | The steps change to muting the strings and hitting them on the clicks. Nothing is cut off. | not run |
| 3 | Press Measure and do not play. | You hear 20 steady clicks, comfortably loud. Then it says too few of your hits were heard, and Use stays greyed out. | not run |
| 4 | Press Measure again. Listen to four clicks, then hit muted strings once on each of the next 16, and stop. | It counts your hits as you play. At the end it says how many ms early or late your takes were landing, and how even your hits were. Use can be pressed. | not run |
| 5 | Press Measure again twice more, playing as in step 4. | Each time all or nearly all 16 hits are heard. The three results are close: about 10 ms apart or less if you play evenly. | not run |
| 6 | Strum a chord, let it ring, and press Measure again at once. Mute the strings, then play as in step 4. | All or nearly all hits are heard, though the strings still rang as it started. | not run |
| 7 | Press Measure again. Do not play on the fifth click, but hit all the others. | It says your first hit was not heard. Use is greyed out. | not run |
| 8 | Press Measure again and hit the strings at random, not on the clicks. | It says your hits were too uneven, that too few were heard, or that the first was not heard. Use is greyed out. | not run |
| 9 | Measure once more, playing on the clicks, and press Use. | The window closes and Recording offset shows a new number. | not run |
| 10 | Press OK. Record yourself hitting muted strings along with the metronome, then play the take with the song. | Your hits sit on the clicks, better than before calibrating if you were off. | not run |
| 11 | Open Tools > Audio Device... and press Calibrate... again. | Play along on my guitar is chosen already. | not run |
| 12 | Choose Cable or microphone and press Measure. | The clicks start quiet and get louder. It says no click was heard, and suggests playing along. | not run |
| 13 | Press Cancel in both windows. | The offset you used in step 9 is still there when you open Audio Device... again. | not run |
| 14 | Press Calibrate... once more. | Play along on my guitar is still chosen: the cable was tried, but its result was not used. | not run |

## Notes

- Known, not to report: playing along is less exact than a cable. The result includes how early or late you tend to
  play, and changes a little each time.
- Known, not to report: playing along does not check whether the driver's delay changes when the device is opened again.
- Known, not to report: when the clicks take more than about 375 ms to reach you, as they can over Bluetooth, playing along
  finds nothing, and says that your first hit was not heard or that your hits came long before the clicks. Listen over
  a cable instead.
- The tests cover the measuring on a simulated player: late, uneven, missed and faint hits, strings that ring on, long
  delays, noise, a device that stops. No real guitar or amplifier was used while building.
