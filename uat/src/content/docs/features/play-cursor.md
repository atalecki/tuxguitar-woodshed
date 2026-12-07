---
title: Play cursor
description: While a song plays, a coloured line glides over the score and the tab of the measure being played.
sidebar:
  order: 45
---

## What it tests

Branch `feature/play-cursor`, commit `a644850d6`. While a song plays, a vertical line in the play colour (the colour
of the notes being played) runs over the score and the tab of the playing measure. It stands on a beat when that beat
sounds and glides on to the next one while the beat lasts, so it moves through long notes and rests too. During a
measure's last beat it glides to the barline. **Transport > Play Cursor** turns it on or off, also while playing.

## Setup

Close any running TuxGuitar first (it holds the jar the build replaces). Check out the commit above, then build and
launch with the VS Code task **app: build + run**. Open a song with score and tab shown (View > Score and View >
Tablature), with some long notes (half or whole) and some quick ones.

Your own configuration predates this option, so it starts off: tick **Transport > Play Cursor** once (TuxGuitar
remembers it when it closes). A new configuration has it on.

## Steps

| #   | Do                                                                    | Expect                                                                                                         | Result  |
| --- | --------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------- |
| 1   | Open the Transport menu.                                              | **Play Cursor** is listed under Continuous scrolling, with a tick box.                                         | not run |
| 2   | Tick **Play Cursor**, put the caret on the first measure, press Play. | A coloured vertical line runs from just above the score staff to just below the tab, at the first beat.        | not run |
| 3   | Watch a measure of quick notes.                                       | The line moves smoothly from note to note and passes over each note as you hear it.                            | not run |
| 4   | Watch a measure with a half or whole note.                            | The line keeps gliding through the long note at a steady pace and does not wait on it.                         | not run |
| 5   | Watch the end of a measure and the start of the next.                 | The line reaches the barline as the measure ends, then appears at the next measure's first beat.               | not run |
| 6   | Watch a measure the line has left.                                    | No trace of the line is left behind in it.                                                                     | not run |
| 7   | Set Transport > Mode to 50 % tempo and play again.                    | The line moves at half the speed and still reaches each note as it sounds.                                     | not run |
| 8   | Untick **Transport > Play Cursor** while the song plays.              | The line disappears at once; the played-beat box (if Highlight Played Beat is on) still jumps beat to beat.    | not run |
| 9   | Tick it again while the song plays.                                   | The line comes back in the playing measure.                                                                    | not run |
| 10  | Turn on Transport > Continuous scrolling, stop, then play again.      | The line still glides while the score scrolls, and stays on the notes being heard.                             | not run |
| 11  | Stop playing.                                                         | The line is gone; the caret is where playback stopped.                                                         | not run |
| 12  | Close and reopen TuxGuitar, then open the Transport menu.             | **Play Cursor** is still ticked.                                                                               | not run |

## Notes

- Already covered by tests (TestPlayCursor in TuxGuitar-lib): where the line stands at a beat's start, its position
  between two beats, the glide to the barline, a measure widened by justification, and its top and bottom over score
  and tab. These steps check what the tests cannot: that it moves smoothly, in time with the sound, and leaves no trace.
- With only the score shown, the line spans the staff; it does not stretch to notes far above or below it.
- The line is drawn over the notes; at the moment a note sounds, the line covers its left edge.
