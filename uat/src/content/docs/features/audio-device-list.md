---
title: Audio devices connected after the start
description: An amplifier or interface switched on after TuxGuitar started is found by Audio Device, Record and recorded sessions.
sidebar:
  order: 63
---

## What it tests

Branch `feature/play-along-calibration`, commit `9eeb6ea0f`. TuxGuitar finds audio devices connected after it started, shows them
without a Host API chosen, and never records from another input than the one you chose.

## Setup

You need a USB amplifier or interface with an input (below: the amplifier, for example a Spark Mini) and a guitar.
Speakers or headphones that stay connected are the other output. Close any running TuxGuitar and disconnect the
amplifier. Build and launch with the VS Code task **app: build + run**, at commit `9eeb6ea0f` or later. In Settings > Sound, the
MIDI Port is "TuxGuitar Synthesizer". Open a song with one guitar track, saved under a name of its own.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | With the amplifier disconnected, open Tools > Audio Device... and choose (default) as Host API. | The Input and Output lists name the devices of your computer, not only (default). The amplifier is not among them. | not run |
| 2 | Press Cancel. Switch the amplifier on and connect it. Wait until Windows shows it, then open Tools > Audio Device... again. | The amplifier is in the Input list. | not run |
| 3 | Choose the amplifier as Input. | Host API changes from (default) to a name, such as MME. | not run |
| 4 | Click OK, press Record, play a few notes and press Stop. | If TuxGuitar asks for an input, choose the first. A take appears with what you played on the amplifier. | not run |
| 5 | Close TuxGuitar and disconnect the amplifier. Start TuxGuitar, open the song and press Record. | Nothing is recorded. The status line says that the amplifier was not found and names it. | not run |
| 6 | Connect the amplifier, wait until Windows shows it, and press Record. Play a few notes and press Stop. | It records after a short pause. The take holds what you played on the amplifier. | not run |
| 7 | Close TuxGuitar and disconnect the amplifier. Start TuxGuitar and open the song. In Play Mode, turn on Record and score this session for interleaved practice, and press Start. | An error message says that the amplifier was not found and names it. No session starts. | not run |
| 8 | Connect the amplifier, wait until Windows shows it, and press Start again. | The session starts and records your playing. | not run |
| 9 | Stop the session. Play the song, and open Tools > Audio Device... while it plays. | The song plays on without a gap. | not run |
| 10 | Press Cancel and stop the song. Choose ASIO as Host API and the amplifier's ASIO driver as Input and Output, if it has one. Click OK, then record a few notes. | The song sounds from the amplifier and the take holds what you played. | not run |
| 11 | Open Tools > Audio Device... three times, pressing Cancel each time, then play the song. | The window opens each time, after a short pause. The song sounds as before, its plugins included. | not run |
| 12 | Choose the amplifier as in step 3 and click OK. Close TuxGuitar and disconnect the amplifier. Start TuxGuitar, open the song and play it. While it plays, connect the amplifier, wait until Windows shows it, and press Record. Play a few notes and press Stop. | The song stops for a moment, then plays from the caret and is recorded. The take holds what you played on the amplifier. | not run |
| 13 | Close TuxGuitar and disconnect the amplifier. Start TuxGuitar and open Tools > Audio Device.... | The Input list shows the amplifier's name followed by (not connected), and nothing is cut off. | not run |
| 14 | Click OK and press Record. | Nothing is recorded. The status line still names the amplifier as not found. | not run |
| 15 | Connect the amplifier, wait until Windows shows it, and press Record. Play a few notes and press Stop. | The take holds what you played on the amplifier. | not run |

## Notes

- Known, not to report: while the song plays, a recording runs or a practice session is under way, the lists stay as they
  were. Stop first, then open the window.
- Known, not to report: pressing Record while the song plays and the amplifier is missing stops the song, also when the
  amplifier is not found.
- Known, not to report: opening the window reopens the audio device, and VST3 plugins with it. An open plugin window
  may close or blink.
- Known, not to report: an amplifier disconnected while TuxGuitar has it open is noticed only once TuxGuitar looks
  again, for example as Audio Device opens.
- Windows (MME) cuts long device names, in the message too.
