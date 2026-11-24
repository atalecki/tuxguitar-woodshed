---
title: Group sizes follow the unit
description: Interleaved Practice greys out Measures per line and Lines per page unless the unit chosen is made of them.
sidebar:
  order: 46
---

## What it tests

Commit `f455b8883` on `feature/play-mode-training`. In Player > Play Mode > Interleaved Practice, Measures per line and
Lines per page used to stay enabled whatever "Each turn plays" said. Now only the group sizes that make up the unit
chosen are enabled, as Interleaved Click-Up already did:

| Each turn plays | Measures per line | Lines per page |
| --------------- | ----------------- | -------------- |
| A measure       | greyed out        | greyed out     |
| A line          | enabled           | greyed out     |
| A page          | enabled           | enabled        |
| A beat          | greyed out        | greyed out     |

## Setup

Check out `f455b8883`, then build and launch with the VS Code task **app: build + run**. Open a song of at least 16
measures.

## Steps

| #   | Do | Expect | Result |
| --- | -- | ------ | ------ |
| 1   | Open **Player > Play Mode**, choose **Interleaved Practice**, and set "Each turn plays" to **A measure**. | Measures per line and Lines per page are both greyed out, keeping their values. The other fields are as before. | not run |
| 2   | Set "Each turn plays" to **A line**. | Measures per line is enabled. Lines per page stays greyed out. | not run |
| 3   | Set "Each turn plays" to **A page**. | Both are enabled. | not run |
| 4   | Set "Each turn plays" to **A beat**. | Both are greyed out. | not run |
| 5   | Set it to **A page**, Measures per line **2**, Lines per page **2**. Press **Start**, then stop. Press **F9**. | Play Mode opens on Interleaved Practice, "A page", both fields enabled with 2 and 2. | not run |
| 6   | Set "Each turn plays" to **A measure** and press **Start**, with the range #1 to #4 and 4 turns. | The session plays single measures from 1 to 4. The greyed-out group sizes change nothing. | not run |
| 7   | Choose **Interleaved Click-Up** and step its "Each section is" through measure, line and page. | Its Measures per line and Lines per page grey out the same way as in the table above. | not run |

## Notes

- Which group sizes each unit is made of is covered by `TestPracticeUnitKind` in lib. Both panels read it from there.
  The window itself has no automated test.
