---
title: Performance scoring, slice 7 (packaging)
description: A normal build and the Windows installer ship the note detector's code in note-detector, with Basic Pitch's licence and NOTICE and NOTE-DETECTOR-NOTICE.txt; the download offer names the licences; scoring works from a clean build; the Takes window greys its buttons as soon as a recording starts.
sidebar:
  order: 48
---

## What it tests

Commits `3829b8d3b` to `a8a9b7ef9` on `feature/performance-scoring`. TuxGuitar now ships the note detector's own code,
so nothing has to be copied by hand:

- `note-detector/tuxguitar-audio-detector-basicpitch.jar` next to `tuxguitar.exe` (on macOS inside the app, in
  `Contents/MacOS/note-detector`). It is not in `lib` or `share/plugins`: TuxGuitar loads it only for scoring, with the
  ONNX Runtime it downloads, in a class loader of its own.
- Beside it, Basic Pitch's licence and NOTICE: `note-detector/BASIC-PITCH-LICENSE.txt` and
  `note-detector/BASIC-PITCH-NOTICE.txt` (also inside the jar, as `META-INF/LICENSE` and `META-INF/NOTICE`).
- `NOTE-DETECTOR-NOTICE.txt` next to TuxGuitar's other notices (`AUDIO-NOTICE.txt`, `WOODSHED-GUITAR-NOTICE.txt`): what
  ships, what is downloaded, their licences, ONNX Runtime's MIT licence text, and that ONNX Runtime's telemetry is off.

Announced defaults:

- The download offer names the licences: "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's
  ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?". It does not link them (TuxGuitar's dialogs
  have no links); the notices are in the files above.
- ONNX Runtime's official builds collect telemetry (its own `Privacy.md` says so). TuxGuitar turns it off: the note
  detector tells ONNX Runtime not to send any as it loads, and `tuxguitar.sh` (Linux, macOS) sets
  `ORT_DISABLE_TELEMETRY=1`.

Also in this slice: the Takes window greys its buttons as soon as a recording starts and enables them again when it ends
(before, only when the window next refreshed).

## Setup

1. Close TuxGuitar if it runs. Run the VS Code task **app: clean build** (a clean build of the Windows app; it takes a
   few minutes). The app is then in
   `desktop/build-scripts/tuxguitar-windows-swt-x86_64/target/tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64/`, called "the
   build folder" below.
2. Delete the folder `%APPDATA%\tuxguitar\note-detector` (the detector's downloaded files), so the download is offered
   again. You need an internet connection for steps 6 and 7 (about 49 MB).
3. For steps 8 to 10 and 14: your audio interface with your guitar's DI (or line-in) on an input channel, and a song as in
   slice 5's page (**Performance scoring, slice 5 (desktop)**, song A: one guitar track with simple notes and an audio
   track recording your input channel, armed).
4. Steps 11 to 13 need InstallBuilder (`builder` on the PATH). Without it, leave them `not run`.

To read this page while you test, run the task **uat: build + view**.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open the build folder in Explorer. | Next to `tuxguitar.exe`: a `note-detector` folder, and `NOTE-DETECTOR-NOTICE.txt` beside `AUDIO-NOTICE.txt`, `WOODSHED-GUITAR-NOTICE.txt`, `MPL-2.0.txt` and `COPYING-GPL3.txt`. | not run |
| 2   | Open the `note-detector` folder. Then look in `lib` and `share\plugins`. | `note-detector` holds `tuxguitar-audio-detector-basicpitch.jar` (about 20 KB), `BASIC-PITCH-LICENSE.txt` and `BASIC-PITCH-NOTICE.txt`. Neither `lib` nor `share\plugins` holds a file with "detector" or "onnx" in its name. | not run |
| 3   | Open `NOTE-DETECTOR-NOTICE.txt`. | It names the jar (a port of Basic Pitch v0.4.0, Copyright 2022 Spotify AB, Apache License 2.0), `nmp.onnx` (downloaded, same licence), `onnxruntime-1.31.1.jar` (downloaded, MIT, with its `ThirdPartyNotices.txt` and `Privacy.md` inside), a section "How the licences fit together" (the detector's code stays Apache-2.0; distributions with it are under the version 3 LGPL/GPL), a section "ONNX Runtime and telemetry" saying TuxGuitar turns it off, and ends with the MIT License text, "Copyright (c) Microsoft Corporation". | not run |
| 4   | Open `BASIC-PITCH-LICENSE.txt` and `BASIC-PITCH-NOTICE.txt`. Then open `AUDIO-NOTICE.txt` and read its last paragraph. | The licence starts "Copyright 2022 Spotify AB" then "Apache License, Version 2.0, January 2004". The NOTICE starts "Basic Pitch / Copyright 2022 Spotify AB" and lists Librosa, mir_eval, numpy, pretty-midi, resampy, scipy and tensorflow. `AUDIO-NOTICE.txt` ends by pointing to `NOTE-DETECTOR-NOTICE.txt`. | not run |
| 5   | Copy the jar somewhere, rename the copy to `.zip` and open it (or open the jar with 7-Zip). | It holds `META-INF/LICENSE` and `META-INF/NOTICE` (the same texts as in step 4) and the classes under `app/tuxguitar/audio/detector/basicpitch`. Delete the copy. | not run |
| 6   | Start TuxGuitar by double-clicking `tuxguitar.exe` in the build folder. Open song A, open **Tools > Recording...** and tick **Score my takes**. | The **Note Detector** window reads "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?", with **Download** and **Cancel**. The text fits the window (not cut off). | not run |
| 7   | Press **Download** and wait. | The bar fills; the window closes by itself; **Score my takes** stays ticked. `%APPDATA%\tuxguitar\note-detector` now holds `nmp.onnx` and `onnxruntime-1.31.1.jar`, and no `.part` file. | not run |
| 8   | Open **Tools > Takes...** beside the score, on the audio track, with a take chosen if there is one. Put the caret on measure 1 and press **Record**; watch the Takes window as the recording starts. Play the notes of track 1 for 4 measures, then stop. | The Takes window's buttons grey out at once when the recording starts (not only later). When the recording ends, the new take appears at the top of the list and the buttons for the chosen take are enabled again. | not run |
| 9   | Answer the **Score Against** question if it comes (Track 1, OK) and wait for scoring. | "Scoring take N… NN%" in the Recording window, then the **Score Results** window opens with a score from 0 to 100 and coloured tab notes, as in slice 5. No error about the note detector. | not run |
| 10  | Close TuxGuitar, start it again with `tuxguitar.exe`, open song A, choose a take in **Tools > Takes...** and press **Score Again**. | No download is offered; the take is scored again. Close TuxGuitar. | not run |
| 11  | With InstallBuilder: in a terminal at the repository root, `cd desktop\build-scripts\tuxguitar-windows-swt-x86_64-installer` and `mvn -DskipTests package`. | The build ends with BUILD SUCCESS and `target\tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64-installer.exe` exists. | not run |
| 12  | Run the installer into a new folder (for example `C:\Temp\tg-install`). Open that folder. | It holds `note-detector` (the jar, `BASIC-PITCH-LICENSE.txt`, `BASIC-PITCH-NOTICE.txt`) and `NOTE-DETECTOR-NOTICE.txt`, as in steps 1 and 2. | not run |
| 13  | Delete `%APPDATA%\tuxguitar\note-detector` again, start the installed TuxGuitar from the Start menu, tick **Score my takes**, download, record a take and let it be scored. Then uninstall it. | As steps 6, 7 and 9: the offer names the licences, the download installs, the take gets a score. The uninstaller removes `note-detector` from the install folder. | not run |
| 14  | Nothing is sent while scoring. Start TuxGuitar from the build folder and open song A. Open **Resource Monitor** (Start, type `resmon`), go to its **Network** tab and, under **Processes with Network Activity**, tick TuxGuitar's Java process (`javaw.exe` or `java.exe`; if there are several, the one that appears when TuxGuitar starts). Then record a short take with **Score my takes** ticked and let it be scored, or press **Score Again** on a take in **Tools > Takes...**. Watch **Network Activity** and **TCP Connections** for the whole scoring. | While TuxGuitar scores, its Java process has no network activity and no TCP connection, in particular none to an address ending in `microsoft.com` or `events.data.microsoft.com`. (The download in step 7 is the only time TuxGuitar connects, and only to `repo1.maven.org` and `raw.githubusercontent.com`.) | not run |

## Notes

- Checked by the build and tests, not needed by hand: the clean Windows build's layout; the detector loaded from the
  built folder with TuxGuitar's home set as `tuxguitar.exe` sets it (in its own class loader, not on the app's class
  path); the Linux and macOS builds' audio profile (`-Daudio=true`) copying the jar to `note-detector` under TuxGuitar's
  home (`Contents/MacOS/note-detector` in the macOS app); the offer's text; the session telling the Takes window when a
  recording starts and ends; listening live (which measures play, which tracks are silent).
- Not checked here: Linux, macOS and the Windows JFX build were not built end to end on this machine (no native
  toolchains for them, JavaFX not downloaded); whether ONNX Runtime sends anything over the network was not measured
  by the tests, only turned off as its documentation says; step 14 checks it by hand on Windows.
- The licence notice's "How the licences fit together" section says the note detector's code stays Apache-2.0 and
  that distributions including it are distributed under the version 3 LGPL/GPL, which are compatible with it.
- FreeBSD and the Linux Qt build have no audio features, so they have no scoring and no `note-detector` folder.
