---
title: Performance scoring, slice 5 (desktop)
description: Score my takes and its preset in the Recording window, the note detector's download dialog, the question which tab track, scoring in the background with its progress, the Results window, verdict colours on the tab, Score Again, undo and saving.
sidebar:
  order: 46
---

## What it tests

Commits `4f4a77424` to `2c3502658` on `feature/performance-scoring`. After a recording, TuxGuitar scores each take
against a tab track while you keep working, then shows the result: a score from 0 to 100, Pitch, Timing and Length, the
tuning, how many notes were right, wrong, missed, early, late or short and how many extra notes you played, and a row
per measure. While the **Score Results** window is open the tab's notes are coloured by their verdict:

- **green**: right (all its points);
- **amber**: the right pitch, but early, late or cut short (part of its timing or length points);
- **red**: a wrong pitch or missed (no points);
- no colour: a ghost note left out, a note in a measure you changed since scoring, a note outside the take.

The line under the measure list says the verdict of the note under the caret, in the words of the verdict
(`m1b2 1:2: late 100 ms`, `wrong pitch (played F4)`). Scoring my takes and its preset are remembered by TuxGuitar,
not saved in the song.

## Setup

Build and launch commit `2c3502658` (or later) with the VS Code task **app: build + run** (lib and the audio module
changed: run **maven: install shared modules** first if the task does not).

Until slice 7 packages it, put the note detector's code beside the app by hand, once:

1. In a terminal at the repository root: `mvn -f common/TuxGuitar-audio-detector-basicpitch/pom.xml package`.
2. Copy `common/TuxGuitar-audio-detector-basicpitch/target/tuxguitar-audio-detector-basicpitch-9.99-SNAPSHOT.jar` to
   `desktop/build-scripts/tuxguitar-windows-swt-x86_64/target/tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64/note-detector/`
   and rename it `tuxguitar-audio-detector-basicpitch.jar` (make the `note-detector` folder).

Then:

- The note detector's downloaded files go to `%APPDATA%\tuxguitar\note-detector`. **Delete that folder** before
  step 1 so the download is offered. You need an internet connection for steps 3 and 4 (about 49 MB).
- **Tools > Settings > Sound**: MIDI Port **TuxGuitar Synthesizer**. **Tools > Audio Device...**: your audio interface,
  with your guitar's DI (or line-in) on an input channel.
- Song A: **File > New**, one guitar track, 8 measures of 4/4 at 90 bpm, simple single notes you can play (a quarter
  note on every beat), and in measure 5 a chord. **Tools > Add Audio Track** recording your guitar's input channel,
  then arm it (**Tools > Arm / Disarm Track**).
- Song B: like song A, plus a second guitar track named "Lead" with a few notes, and a drum track.
- Keep **Tools > Recording...** open beside the score while you work (it is not modal).

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1   | With song A open, open **Tools > Recording...**. | Under the Record line: a **Score my takes** box (unticked) and a drop-down showing **Normal** (its tooltip says "Preset"); the line under them is empty. | not run |
| 2   | Open the preset drop-down. | Relaxed, Normal, Strict. Leave it on Normal. | not run |
| 3   | Tick **Score my takes**. | The box greys out. A **Note Detector** window opens: "The note detector (Basic Pitch) is not installed. Download it now (48.8 MB)?" with an empty bar, **Download** and **Cancel**. You can still click and scroll the score behind it. | not run |
| 4   | Press **Cancel**. | The window closes; the box is unticked and enabled again. No error message (you declined). `%APPDATA%\tuxguitar\note-detector` holds nothing. | not run |
| 5   | Tick the box again, press **Download**, then press **Cancel** while the bar is moving. | The text reads "3.2 of 48.8 MB" and climbs; on Cancel the window closes, an error message says "The download of the note detector was cancelled.", the box is unticked. The folder holds no `.part` file. | not run |
| 6   | Turn off the network (airplane mode). Tick the box, press **Download**. | The window closes; an error message says "The note detector could not be installed: the download site cannot be reached."; the box is unticked. Turn the network back on. | not run |
| 7   | Tick the box, press **Download**, and while it downloads scroll the score and move the caret. | The bar fills and the text climbs to "48.8 of 48.8 MB"; the app stays responsive throughout. The window closes by itself; the box is ticked and enabled. The folder holds `onnxruntime-1.31.1.jar` and `nmp.onnx` only. | not run |
| 8   | Set the preset to **Strict**. Quit TuxGuitar and start it again. Open **Tools > Recording...**. | The box is ticked and the preset is **Strict**, with no download offered. (`%APPDATA%\tuxguitar\config\plugins\tuxguitar-audio.cfg` has `audio.scoring.on=true` and `audio.scoring.preset=STRICT`.) Set the preset back to **Normal**. | not run |
| 9   | Untick the box, quit and restart, open **Tools > Recording...**; then tick it again. | After the restart the box is unticked. Ticking it again turns it on at once, with no download window (the detector is installed). | not run |
| 10  | In song A, put the caret on measure 1 and press **Record**. Play the part through measure 8, with two deliberate mistakes: in measure 2 one wrong note, in measure 3 one note clearly late. Let the recording end. | No question which track (song A has one tab track). The line under the box reads "Scoring take 1… 12%", the number rising, while you can still scroll and click the score; then "Scored take 1: NN". | not run |
| 11  | Look at the **Score Results** window that opened when scoring finished. | "Take 1 of Audio …, against Track 1 (Normal), scored <today's date and time>"; "Score NN"; "Pitch … Timing … Length …"; "Tuning: in tune" (or "about 20 cents flat" on a flat guitar); "Right … Wrong pitch 1 … Late 1 … Extra …"; a list "Measure 1: 100", "Measure 2: 88", …, one row per measure recorded. | not run |
| 12  | Look at the tab while the window is open. | The notes you played well are green, the late note of measure 3 amber, the wrong note of measure 2 red. A missed note (if any) is red. Notes outside the recorded measures have their usual colour. | not run |
| 13  | Click the red note, then the amber note, then a green one, then an empty string of a beat. | The line at the foot of the window reads "At the caret: m2b3 1:5: wrong pitch (played G4)" (your note and pitch), then "… late 120 ms" (the amount you were late, to 5 ms), then "…: right", then nothing. | not run |
| 14  | Click the row "Measure 5: …" in the list. | The caret jumps to the first beat of measure 5 of the guitar track; the caret line shows that beat's verdict. | not run |
| 15  | Close the Score Results window. | The tab's colours are gone at once. | not run |
| 16  | Open **Tools > Score Results...**. | The window opens again on take 1's result, the colours back. | not run |
| 17  | With the window open, change the fret of a note in measure 2 (type another number on it). | Measure 2's row reads "Measure 2: changed since scoring"; measure 2's notes lose their colours, the others keep theirs; under the counts: "The tab has changed since scoring." and a **Score Again** button. The score itself does not change. | not run |
| 18  | Press **Score Again**. | The progress line shows "Scoring take 1…" then "Scored take 1: NN"; the window shows the new result: no "changed" line, no Score Again, measure 2 coloured against its new fret (likely red now). | not run |
| 19  | **Edit > Undo** once. | The previous result is back (measure 2 "changed since scoring", Score Again shown). **Edit > Redo** brings the new result back. | not run |
| 20  | **Edit > Undo** twice (Score Again's result, then the fret change), watching measure 2; then Undo once more, then once more again. | After the second Undo measure 2 has its colours again. The third removes the first result: the window says "This take's result is no longer in the song." and the tab has no colours, but the take is still there (it plays). The fourth removes the take. **Edit > Redo** twice: take and result back, colours back. | not run |
| 21  | **File > Save As** song A, close it, open it again, **Tools > Score Results...**. | The same score, sub-scores, tuning, counts, rows and scored date as before saving; the colours are back. | not run |
| 22  | Open song B (two guitar tracks, a drum track, an armed audio track). Record a few measures. | When the recording ends a **Score Against** dialog asks "Score the takes against which track?" with a drop-down of **1: Track 1** and **2: Lead** only (no drums, no audio track), Track 1 chosen. Choose **2: Lead**, **OK**: scoring runs against Lead. | not run |
| 23  | Record again in song B. | The question offers **2: Lead** first (the one you chose last). Press **Cancel**: nothing is scored, no progress line, no Results window; the takes are kept. | not run |
| 24  | Set the Loop Range to two measures, turn on **Play looped**, record two passes, answer the question. | One question for the whole recording; the progress line goes "Scoring take N… 0%" up to "Scoring take N+1… 100%", then "Scored take N+1: …"; the Results window shows the second pass's take. One **Edit > Undo** removes both passes' results. | not run |
| 25  | Untick **Score my takes** and record once more. | No question, no progress, no Results window. **Tools > Score Results...** still shows the last scored take. | not run |
| 26  | In a song with no scored take, open **Tools > Score Results...**. | "No take in this song has been scored yet." and nothing else; no colours. | not run |

## Notes

- Not in this slice: the **Takes** window, listening to a take (the Results window has no **Listen** yet) and when a
  take was recorded (slice 6); packaging the note detector's code and its licence notices (slice 7).
- "The note detector is in use until TuxGuitar restarts…" shows only when files loaded in this run are found damaged
  and you agree to download them again; it is covered by the tests and need not be forced by hand.
- On an Intel Mac or Windows on ARM, ticking the box says "The note detector is not available on this computer." and
  stays off; covered by the tests.
- The tests already cover: the scores, counts, rows, colours and caret words for each verdict; scoring in the
  background with the take deleted, undone or the tab changed meanwhile; the progress readings; the download's
  progress, cancel and failures; the settings remembered and how TuxGuitar starts with them.
- New texts are in English in every language until translated.
