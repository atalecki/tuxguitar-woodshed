---
title: Manual test session, 2026-11-18
description: One build of PRs #11 to #30 and three local fixes, and the order to run their UAT pages in.
sidebar:
  order: 0
---

## What it tests

Commit `d5db5fd0f` on `test/manual-2026-11-18`: `feature/embedded-editors-follow-ups` (the stack of open PRs #11 to
#27) with `fix/hang-scenario-expects-restart` (#28), `fix/parameter-slider-width` (#29), `fix/plugin-text-box-keys`
(#30) and the local-only `fix/vst3-all-notes-off`, `fix/unchanged-set-no-undo` and `fix/default-reload-no-rekeep`
merged in. This session runs every UAT page those branches added, against one build.

- **App folder**:
  `C:\Users\actal\wt\manual-test\desktop\build-scripts\tuxguitar-windows-swt-x86_64\target\tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64`
- **Start it with**: `tuxguitar.exe` in that folder (it finds Java through `JAVA_HOME`). Do not use `tuxguitar.bat`:
  it expects a `jre` folder this build does not have.
- The VST3 host (`lib\tuxguitar-vst3-host.exe`), Woodshed Guitar (`vst3\Woodshed Guitar.vst3`) and its shipped
  profiles (`profiles\`) in that folder were built from this commit.

## Setup

- **This one build replaces each page's "Build and launch" line.** Where a page says to build and launch with the VS Code
  task **app: build + run**, start `tuxguitar.exe` above instead; "at commit ... or later" holds for every page here.
  Where a page names the install folder `desktop/build-scripts/tuxguitar-windows-swt-x86_64/target/...`, use the app
  folder above.
- **Your own settings are used.** TuxGuitar reads and writes your configuration in `%APPDATA%\tuxguitar`
  (`C:\Users\<you>\AppData\Roaming\tuxguitar`), and several pages change it (default instruments, the profile, the
  Sound Chain panel, a key binding). To keep your settings, close TuxGuitar and copy that folder first, for example
  `robocopy "%APPDATA%\tuxguitar" "%USERPROFILE%\tuxguitar-config-backup" /E`, and copy it back when the session is done.
- **Test plugins.** The app's `vst3` folder holds only Woodshed Guitar; use your real plugins wherever a page allows.
  Pages marked **Test plugin** below need one of TuxGuitar's test plugins. They were built with this commit, in
  `C:\Users\actal\wt\manual-test\common\TuxGuitar-vst3\native-build\VST3\Release\` (Test Tone, Test Clip 0.5, Test
  Gain, and others); a page that says `common/TuxGuitar-vst3/native-build/VST3/Release/` means that folder.
  - To add one for a page: copy its `.vst3` folder (for example `Test Tone.vst3`) into the app's `vst3` folder, next
    to `Woodshed Guitar.vst3` (no administrator rights needed), then Tools > Sound Chain... > **Scan again**.
  - When the page is done: set any default instrument that names it back (Settings > Sound > Default instruments),
    delete its folder from the app's `vst3` folder, and press **Scan again**.
- Times are rough, setup included; the whole session is about 7 hours, so spread it over several sittings. Mark each
  page's own steps on that page, and the page itself here.

## Steps

Run the pages in this order: the most important and most changed first.

### Sound Chain panel and embedded editors

| #   | Run                                                                       | Covers                                                                                                                                                       | Time   | Result  |
| --- | ------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------ | ------- |
| 1   | [Sound Chain panel, 2 - the docked panel](/features/sound-chain-panel/)    | The track's sound chain at the foot of the main window, View > Show Sound Chain and F8. **Test plugin** Test Gain and Test Clip 0.5, unless you have an effect with an editor (TONE3000) and one without. | 35 min | not run |
| 2   | [Plugin editors inside the app, 1](/features/embedded-editors/)           | The picked plugin's own editor inside the panel, across its width; Hide editor. Needs a real effect with a fixed-size editor for steps 8 and 9.             | 15 min | not run |
| 3   | [Sound Chain panel, 3](/features/sound-chain-panel-follow-ups/)           | The default's editor after Undo, and Parameters for a default. **Test plugin** Test Tone for steps 7 to 12.                                                 | 15 min | not run |
| 4   | [Sound Chain panel, 1 - the dialog still works](/features/sound-chain-panel-1-dialog/) | The Sound Chain dialog greys, enables and changes the chain as before. **Test plugin** Test Clip 0.5 and Test Gain, unless you have real ones (with and without an editor). | 15 min | not run |

### Keys

| #   | Run                                                                       | Covers                                                                                                                  | Time   | Result  |
| --- | ------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 5   | [Plugin editors inside the app, 6 - keys](/features/editor-keys/)          | TuxGuitar's Ctrl, Alt and function-key shortcuts still work while an embedded editor has the focus; plain keys go to the plugin. | 10 min | not run |
| 6   | [Text-editing keys in a plugin's text box](/features/plugin-text-box-keys/) | Copy, paste, undo, word jumps and the like work in a plugin's standard text box (#30). Needs a real plugin with a standard Windows text box, else steps 8, 9 and 11 only. | 10 min | not run |

### Watchdog

| #   | Run                                                                   | Covers                                                                                                                                                                                       | Time   | Result  |
| --- | --------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 7   | [Plugin editors inside the app, 2 - a plugin that stops responding](/features/editor-watchdog/) | A hung editor is ended within about 2 seconds and the plugin plays again (#28 made it restart in the background). **Test plugin** Test Gain. Steps 3 to 6 need a Java debugger's console, which `tuxguitar.exe` has not: run them only with a real plugin that hangs, else leave them `not run`. | 10 min | not run |

### Pop-out

| #   | Run                                                              | Covers                                                                                                         | Time   | Result  |
| --- | ---------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 8   | [Plugin editors inside the app, 3 - Open in window](/features/editor-pop-out/) | Open in window is remembered per plugin; Put back; a window opens where it was left. A second screen helps.   | 10 min | not run |

### Parameter rows and slider width

| #   | Run                                                                          | Covers                                                                                                                   | Time   | Result  |
| --- | ---------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------ | ------ | ------- |
| 9   | [Parameter sliders keep their row together](/features/parameter-slider-width/) | The slider stops at about 400 pixels, so name, slider, value and Set stay together (#29). **Test plugin** Test Tone.     | 5 min  | not run |
| 10  | [Plugin editors inside the app, 5 - parameter rows](/features/editor-parameter-rows/) | TuxGuitar's parameter rows for plugins without an editor, in columns. **Test plugin** Test Tone and Test Clip 0.5.       | 10 min | not run |

### Default instruments and Woodshed Guitar

| #   | Run                                                                                | Covers                                                                                                                       | Time   | Result  |
| --- | ---------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 11  | [Default instruments in Settings, slice 2e](/features/default-instrument-settings/) | Settings > Sound chooses each kind's default instrument and the guitar and bass profiles.                                    | 15 min | not run |
| 12  | [Sound Chain and the default instrument, slice 2f](/features/sound-chain-default-source/) | The Sound Chain says what a track without an instrument plays; "Keep in song".                                          | 10 min | not run |
| 13  | [Woodshed Guitar as the default guitar and bass, slice 2d](/features/woodshed-default-guitar/) | Guitar and bass tracks play Woodshed Guitar through the chosen or the shipped profile.                                 | 10 min | not run |
| 14  | [Default instrument follow-ups, slice 2d+](/features/default-instrument-follow-ups/) | A missing profile plays the shipped one; bass gets its own; a failed default is not retried.                                | 15 min | not run |
| 15  | [Default instruments greyed for other MIDI Ports](/features/default-instruments-greyed/) | The Default instruments group greys while the MIDI Port is not the TuxGuitar Synthesizer.                               | 5 min  | not run |
| 16  | [Scan again applies the default instruments](/features/scan-again-applies-defaults/) | Scan again makes the defaults heard. Renames `vst3\Woodshed Guitar.vst3` in the app folder: rename it back afterwards.       | 10 min | not run |
| 17  | [Default instrument by track kind, slice 2b](/features/default-instrument-by-kind/) | A track without an instrument plays its kind's default. Edits `tuxguitar-audio.cfg` with TuxGuitar closed.                  | 10 min | not run |
| 18  | [Default instrument fallback, slice 2c](/features/default-instrument-fallback/)  | A default that is missing plays General MIDI, quietly said. Edits `tuxguitar-audio.cfg`: remove the lines afterwards.        | 10 min | not run |
| 19  | [Woodshed Guitar evens out each profile's loudness](/features/woodshed-even-loudness/) | Profiles play at the same level, so a profile change does not jump the volume.                                         | 10 min | not run |
| 20  | [Woodshed Guitar's editor, scaled and stretched](/features/woodshed-editor-scaling/) | The editor at the screen's scale, in the system font, and dragged wider.                                                     | 10 min | not run |
| 21  | [Woodshed Guitar, the NAM guitar instrument](/features/nam-guitar-instrument/)     | The shipped VST3 instrument plays the tablature through a NAM capture.                                                       | 15 min | not run |
| 22  | [Woodshed Guitar, slice 2](/features/nam-guitar-instrument-2/)                     | A reopened song plays its saved capture; tracks share one stored capture; loading in the background.                         | 15 min | not run |
| 23  | [Woodshed Guitar, slice 3](/features/nam-guitar-instrument-3/)                     | Play waits for a loading profile; the changed-file notice.                                                                   | 10 min | not run |
| 24  | [Woodshed Guitar, slice 4](/features/nam-guitar-instrument-4/)                     | The "still loading" hint. Needs a capture that takes over 5 seconds to load; keep it and `slice4.tg` for page 31.            | 15 min | not run |
| 25  | [NAM capture player keeps its capture](/features/nam-sound-chain-state/)           | TONE3000's loaded capture stays on Play and is saved. Needs TONE3000.                                                        | 10 min | not run |
| 26  | [Saving a plugin edited while nothing plays it](/features/kept-plugin-save/)       | A change made with no sound engine running is what the song saves.                                                           | 5 min  | not run |

### Notes stopping at Stop

| #   | Run                                                                       | Covers                                                                                                          | Time  | Result  |
| --- | ------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------- | ----- | ------- |
| 27  | [A VST3 instrument's note ends at Stop, Pause and a jump](/features/vst3-all-notes-off/) | A held note ends at Stop, Pause, a caret move while playing and a practice turn played again (local fix).      | 5 min | not run |

### Undo fixes

| #   | Run                                                                                  | Covers                                                                                                     | Time   | Result  |
| --- | ------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 28  | [Set with an unchanged value adds no Undo step](/features/unchanged-set-no-undo/)    | Set with the value the plugin already has adds no Undo step (local fix). **Test plugin** Test Clip 0.5 and Test Tone. | 10 min | not run |
| 29  | [Undo after the profile file changed keeps the default out of the song](/features/default-reload-no-rekeep/) | Undoing the keep reloads the profile without keeping the default again (local fix). Needs two NAM captures. | 10 min | not run |

### Translations and language

| #   | Run                                                                     | Covers                                                                                                          | Time   | Result  |
| --- | ----------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 30  | [Plugin editors inside the app, 4 - Woodshed Guitar speaks TuxGuitar's language](/features/woodshed-language/) | Woodshed Guitar's editor follows TuxGuitar's language at once, German included.                                | 5 min  | not run |
| 31  | [Texts through translations](/features/texts-translations/)             | The hints, refusals and audio, VST3 and NAM texts go through the translation files. Uses page 24's setup.       | 30 min | not run |

### Timing

| #   | Run                                                                      | Covers                                                                                                         | Time   | Result  |
| --- | ------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 32  | [Timing without plugin delay compensation](/features/zero-latency-timing/) | A take stops exactly where the song stops; the player stops right after the end. Needs a recorded take.        | 15 min | not run |
| 33  | [Built-in click for Count In and the Metronome](/features/builtin-click/) | A short click made in code, at the percussion track's level, accented on beat 1. Headphones.                  | 20 min | not run |

### Recording and takes

| #   | Run                                                                     | Covers                                                                                                         | Time   | Result  |
| --- | ----------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------ | ------- |
| 34  | [Record says why it is refused](/features/record-refusal-feedback/)     | A refused Record says what to do on the status line, during a practice session too. Binds a key (F9) to Record. | 15 min | not run |
| 35  | [A damaged take no longer keeps a song from opening](/features/damaged-take-opens/) | A song with an unreadable take opens without it, with a warning. Needs 7-Zip or similar.                      | 15 min | not run |

### Practice

No page of this stack is about practice alone; its practice parts are in pages 27 (a turn played again), 33 (Count In)
and 34 (Record during a session). The practice pages below came before this stack (PR #10 and earlier); run them only
as an optional check that nothing else broke.

| #   | Run                                                                        | Covers                                                                    | Time   | Result  |
| --- | -------------------------------------------------------------------------- | ------------------------------------------------------------------------- | ------ | ------- |
| 36  | [What a practice session lets through](/features/practice-session-rules/)  | Moves, mute, solo and markers during a session; Record greyed. Optional.  | 20 min | not run |
| 37  | [Interleaved practice, units per block](/features/practice-blocks/)        | Each turn plays a block of units in a row. Optional.                      | 15 min | not run |

## Notes

- Not in this build: the Sound Chain panel's level meters (`feature/sound-chain-meters`), which are not part of
  PRs #11 to #30.
- The build skipped the automated tests: every branch was tested on its own before it was merged here.
- Pages that edit `%APPDATA%\tuxguitar\config\plugins\tuxguitar-audio.cfg` need TuxGuitar closed first, or it writes
  the file back when it exits.
