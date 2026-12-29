---
title: Audio driver defaults
description: With a host API chosen, "(default)" is that host API's own device, and the Audio Device window says why a device does not open.
sidebar:
  order: 59
---

## What it tests

Branch `feature/audio-driver-defaults`, commit `5451e7cf2`. When you choose a host API (audio driver) such as ASIO and
leave the devices on **(default)**, TuxGuitar uses that host API's own devices. Before, it silently used Windows' MME
devices. When the devices cannot open, a message says why.

## Setup

Close any running TuxGuitar first. Build and launch with the VS Code task **app: build + run**. In Settings > Sound
choose the MIDI Port "TuxGuitar Synthesizer". Open a song that has notes. Write down what Tools > Audio Device... shows,
so you can set it back at the end.

For steps 6 to 8 you need an audio interface with its maker's ASIO driver installed. Without one, do step 5 and leave
6 to 8 at not run.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1 | Open Tools > Audio Device.... Choose Host API MME, leave both devices on (default) and click OK. | No message. | not run |
| 2 | Open the window again. | The top line names a device followed by (MME). | not run |
| 3 | Play the song. | You hear it from Windows' default output. | not run |
| 4 | Choose Host API Windows WASAPI, both devices on (default), and click OK. Open the window again. | Either no message, and the top line names a device followed by (Windows WASAPI). Or an error message with the reason and the names of the input and the output, and the top line says the same. It never names an MME device. | not run |
| 5 | With no ASIO device connected, choose Host API ASIO, both devices on (default), and click OK. | An error message says that no output device was found, and that the TuxGuitar Synthesizer plays through Java Sound. The song still plays. | not run |
| 6 | Close TuxGuitar, connect the interface and start TuxGuitar again. Open Tools > Audio Device.... | The top line names your interface followed by (ASIO). | not run |
| 7 | Play the song, then press Record and play a few notes. | You hear the song from the interface. The take holds what you played into the interface. | not run |
| 8 | If you have several ASIO devices, choose one as the Output device, leave the Input device on (default) and click OK. Record again. | No message. The take comes from the device you chose as output. | not run |
| 9 | Set back what you wrote down in Setup and click OK. | The top line names your usual device. | not run |

## Notes

- "Invalid sample rate" in step 4: TuxGuitar plays at 44100 Hz, and WASAPI only opens a device at the rate set in
  Windows. Set the device to 44100 Hz in Windows' sound settings, or choose MME or DirectSound.
- With Host API on (default) nothing changes: the system's default devices are used.
- At startup a device that does not open gives no message. The log and the top line of Audio Device say why, and Record
  asks you to choose an audio device.
- The tests cover which devices are chosen and the reasons given. They do not cover a real ASIO device: none was
  available when this was built.
