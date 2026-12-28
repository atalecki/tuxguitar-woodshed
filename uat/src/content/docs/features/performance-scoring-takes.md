---
title: Performance scoring, slice 6 (Takes window)
description: The Takes window (Tools > Takes...) and listening to takes - the list with when each take was recorded, Play Alone and Play with the Song, Stop, Use This Take, Delete and undo, Score from the list, Show Score, and the Results window's Listen.
sidebar:
  order: 47
---

## What it tests

Commits `3bd3a95b2` to `035a20ded` on `feature/performance-scoring`. **Tools > Takes...** opens a window (not
modal) listing the takes of an audio track, newest first: `take 2: m1b1 to m5b1, 8.0 s, 2026-11-23 10:20, score 96`
(where the take is, its length, when it was recorded, its score or "not scored"). For the take you choose in the list:

- **Play Alone** plays the song over the take's measures with only that take sounding (the other tracks silent, even
  a newer take or a take you chose for those measures);
- **Play with the Song** plays the take with the other tracks as usual;
- **Stop** stops listening; the song then plays as before (listening changes nothing in the song, adds no undo step);
- **Show Score** opens the Score Results window on that take; **Score** (or **Score Again**) scores it, even with
  "Score my takes" off;
- **Use This Take** chooses it for the measures it covers; **Delete** deletes it. Both can be undone.

The Score Results window has a **Listen** button that opens the Takes window on its take.

How listening meets the transport (announced defaults):

- Listening plays the take's whole measures, from the start of its first measure to the end of its last, wherever the
  caret is, with the Count In and the Metronome as you set them. The player plays them as it plays a selection.
- **Play/Pause** on the transport while listening pauses as usual and ends listening; the next Play plays the song as
  usual from where the caret is.
- **Stop** on the transport (or the window's Stop) ends listening.
- Moving the caret while listening moves the player as when a selection plays: inside the take's measures listening
  goes on from there; before them it starts again at the take's first measure; past them it ends.
- Pressing Play Alone (or with the Song) while the song or another take plays stops that first, then listens.

## Setup

Build and launch commit `035a20ded` (or later) with the VS Code task **app: build + run** (lib and the audio module
changed: run **maven: install shared modules** first if the task does not, then install the audio module:
`mvn -o -f common/TuxGuitar-audio/pom.xml install -Dmaven.test.skip=true`). To read this page while you test, run the
task **uat: build + view**.

The note detector must be installed for steps 18 and 19: its code comes with the build (since slice 7); tick
**Score my takes** in **Tools > Recording...** once and accept the download (see slice 5's page, **Performance
scoring, slice 5 (desktop)**). Then:

- **Tools > Settings > Sound**: MIDI Port **TuxGuitar Synthesizer**. **Tools > Audio Device...**: your audio interface,
  your guitar's DI (or line-in) on an input channel.
- Song A: **File > New**, one guitar track (track 1), 6 measures of 4/4 at 100 bpm, a quarter note on every beat you can
  play. **Tools > Add Audio Track** on your guitar's input channel (track 2), armed (**Tools > Arm / Disarm Track**).
- Keep a song saved before this slice that has takes, if you have one (any song with takes saved with slice 5 or
  earlier). If you have none, skip step 3.

## Steps

| #   | Do | Expect | Result |
| --- | --- | --- | --- |
| 1   | With song A open (no takes yet), click on track 1 and open **Tools > Takes...**. | The **Takes** window opens beside the score (you can still click the score). "Audio track:" shows **2. Audio …** (the song's only audio track, since the caret is on a tab track). The list is empty and reads "This track has no takes."; every button is greyed. | not run |
| 2   | Put the caret on measure 1 and record measures 1 to 2 (stop after measure 2), playing something you recognise (for example open low E on every beat). Wait a minute, then record measures 1 to 4 playing something else (for example the high E string). | After each recording the list refreshes by itself: "take 2: m1b1 to m5b1, … s, <today> <the time it ended>, not scored" on top, "take 1: m1b1 to m3b1, … s, <today> <time>, not scored" below. The two times differ by about the minute you waited. | not run |
| 3   | Open the song saved before this slice (with takes) and its Takes window. | Its takes are listed without a time: "take 1: m1b1 to m3b1, 4.0 s, not scored" (no date). The song opened with no warning. Go back to song A. | not run |
| 4   | **File > Save As** song A, close it, open it again, **Tools > Takes...**. | The same list, with the same recorded times. | not run |
| 5   | Click **take 1** in the list. | Play Alone, Play with the Song, Use This Take, Delete and Score are enabled; Show Score and Stop are greyed. | not run |
| 6   | Put the caret on measure 5. Press **Play Alone**. | Playback starts at measure 1 (not at the caret) and stops by itself at the end of measure 2. You hear only take 1 (your first recording, not take 2, which is newer and would play there), and not track 1. While it plays **Stop** is enabled; when it stops, Stop greys again. | not run |
| 7   | Press the transport's **Play** (not the window's) from measure 1. | The song plays as usual: take 2 in measures 1 to 4 (the newest), track 1 audible. Stop it. | not run |
| 8   | Choose take 1, press **Play with the Song**. | Measures 1 to 2 play with take 1 **and** track 1's notes; it stops at the end of measure 2. | not run |
| 9   | Mute track 2 (the audio track's mute button), choose take 1, press **Play Alone**. | You still hear take 1 (listening sounds the take even with its track muted). Then press the transport's Play from measure 1: track 2 is silent (muted, as usual). Unmute track 2. | not run |
| 10  | Choose take 2, press **Play Alone**, and press the window's **Stop** in measure 2. | Playback stops at once; Stop greys. The transport's Play from measure 1 then plays the song as usual (track 1 audible, take 2 in measures 1 to 4). | not run |
| 11  | Choose take 2, press **Play Alone**; while it plays press **Play Alone** again with take 1 chosen. | The first stops and take 1 starts from measure 1, alone. Let it reach its end. | not run |
| 12  | Choose take 2, press **Play Alone**; while it plays press the transport's **Play/Pause**. Then press Play/Pause again. | The first press pauses (listening ends, Stop greys). The second plays the song as usual from where it paused, the whole song (not only take 2's measures), track 1 audible. Stop it. | not run |
| 13  | Choose take 2, press **Play Alone**; while it plays click measure 3, then measure 6. | Clicking measure 3 moves playback there and it goes on alone to the end of measure 4; clicking measure 6 (past the take) ends listening. | not run |
| 14  | Arm track 2, put the caret on measure 1, press **Record** and, while it records, look at the Takes window, then press **Play Alone**. | While recording the buttons are greyed (they may grey only once the window refreshes); pressing Play Alone does nothing (listening is refused while recording). Stop the recording; a take 3 appears at the top of the list. | not run |
| 15  | Choose **take 1**, press **Use This Take**. Press the transport's Play from measure 1. | Measures 1 to 2 play take 1, measures 3 to 4 still play the newest take there. The song is marked modified. | not run |
| 16  | **Edit > Undo**. Play from measure 1 again. | Measures 1 to 2 play the newest take again. **Edit > Redo** chooses take 1 again; undo it again. | not run |
| 17  | Choose take 1, press **Delete**. Then **Edit > Undo**. | Take 1 disappears from the list at once; after Undo it is back ("take 1: m1b1 to m3b1, …, <its time>, not scored"), and plays as before. | not run |
| 18  | Make sure **Score my takes** is off in **Tools > Recording...**. In the Takes window choose take 2 and press **Score**. | Scoring runs ("Scoring take 2… NN%" in the Recording window if open); the Score Results window opens on take 2; the list now reads "…, score NN" for take 2, and the button for take 2 reads **Score Again**; Show Score is enabled. | not run |
| 19  | Add a second guitar track ("Lead") to song A. Choose take 1 and press **Score**. | The **Score Against** question asks which track, as after a recording. Choose Track 1, OK: take 1 gets a score in the list. | not run |
| 20  | Choose take 1, press **Show Score**. | The Score Results window shows **take 1**'s result (not the latest one, take 1's or 2's whichever was scored last). | not run |
| 21  | In the Score Results window press **Listen**. | The Takes window comes up on track 2 with take 1 chosen. | not run |
| 22  | **Edit > Undo** (the score of step 19). | Take 1's row reads "not scored" again; the button reads **Score**. **Edit > Redo** brings the score back. | not run |
| 23  | Close the Takes window, put the caret on track 1, open **Tools > Takes...** again. | It opens on track 2 (the audio track it showed last), with no take chosen. | not run |
| 24  | Open a new song with no audio track and **Tools > Takes...**. | "Audio track:" is empty and the window reads "This song has no audio track."; all buttons greyed. | not run |

## Notes

- Not in this slice: packaging the note detector's code and its licence notices (slice 7).
- Live, muting or soloing a track does not silence an audio track's takes as it does offline and in an export (existing
  behaviour, not changed here): step 9's second half may still sound take 2 while track 2 is muted. If it does, note
  it; it is reported for a later fix.
- The tests already cover: the list's readings (newest first, measures, length, time, score, a song saved before times
  were kept, after saving and opening again), listening alone and with the song offline (the take over newer takes, the
  other tracks silent or heard, starting at the take's first measure wherever the caret is, a muted track still heard,
  the song as before after Stop or the end, no undo step, the song not modified), refused while recording, Use This
  Take and Delete with undo, and listening's life (a second listen, Stop twice, a stop told late).
- New texts are in English in every language until translated.
