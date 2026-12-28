---
title: A session keeps going through plugin settings
description: Loading a NAM profile, moving a plugin control or bypassing an effect no longer stops an Interleaved Practice session; changing the sound chain itself still does.
sidebar:
  order: 48
---

## What it tests

Commits `11efc2d7e` to `9bb258aab` on `feature/play-mode-training`. Loading a NAM profile into a track's Woodshed
Guitar used to stop an Interleaved Practice (or Click-Up) session at once. The song keeps the plugin's new state as an
undo step, and every undo step but a flag, mute/solo or marker ended the session.

Now a plugin's **settings** keep the session going, and so do their undo and redo. That covers:

- a profile loaded;
- a control moved or a preset chosen in a plugin's own window;
- an effect bypassed;
- the default instrument kept in the song by such a change.

Changing the sound chain **itself** still ends it: adding, removing or moving an effect, choosing another instrument,
or switching MIDI ↔ VST3.

## Setup

Check out `9bb258aab`, then build and launch with the VS Code task **app: build + run**. In Settings > Sound, the
sequencer must be the TuxGuitar Sequencer. Have two NAM captures (`.nam` files) at hand. Open a song of at least 8
measures with a guitar track:

- **Track 1** has the VST3 instrument Woodshed Guitar chosen in its Track Sound panel, and one VST3 effect added (any).
- **Track 2** (another guitar track) has no instrument chosen, so it plays the default instrument, Woodshed Guitar.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Select track 1. In **Player > Play Mode** choose **Interleaved Practice**, range #1 to #8, "A measure", 20 turns, and press **Start**. | The session plays: Count In, a measure, Count In, another… | not run |
| 2   | While it plays, in track 1's Woodshed Guitar panel press **Load profile...** and choose a `.nam` file. | The profile loads (its name shows) and the session **goes on**: the turns keep coming, the guitar now through the new profile. | not run |
| 3   | Still playing, move **Input gain** in Woodshed Guitar's panel. | The sound changes; the session goes on. | not run |
| 4   | Still playing, bypass track 1's effect (its enable switch off). | The effect drops out; the session goes on. | not run |
| 5   | Still playing, click a note in the score to move the caret to another measure, then back to track 1. | The caret moves; the session goes on. This used to stop it when the editor had a new profile. | not run |
| 6   | Press **Ctrl+Z** (Undo) during the session. | The last plugin change is undone (the effect is enabled again); the session goes on. **Ctrl+Y** (Redo) bypasses it again, and the session goes on. | not run |
| 7   | Stop. Select track 2. Start a session again. While it plays, load the other `.nam` file in track 2's Woodshed Guitar panel (the default instrument), then click the score. | The session goes on. Track 2 now keeps Woodshed Guitar in the song with that profile (its panel shows **Keep in song** done). | not run |
| 8   | During a session, **add** a VST3 effect to track 1 (Track Sound panel: Add). | The session **ends** and the player stops: changing the sound chain itself still ends a session. | not run |
| 9   | Start a session of **Interleaved Click-Up** and load a profile during it. | The click-up goes on, as Interleaved Practice does. | not run |

## Notes

- `TestPracticeEdits` (editor-utils) covers which undo steps keep a session, and `TestSoundChainUndo` (audio) covers
  which actions are a plugin's settings.
- The live scenarios in `interleaved_practice.feature` cover loading a capture, moving a control, bypassing an effect
  and adding an effect during a session. Hearing it, and the default-instrument case, are checked here.
