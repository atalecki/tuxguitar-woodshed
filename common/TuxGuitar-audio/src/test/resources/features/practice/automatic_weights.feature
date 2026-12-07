@practice-workflow @automatic-weights
Feature: Automatic weights
  The measures I play badly should come up more often in interleaved practice without my flagging them. TuxGuitar
  remembers how my scored takes scored each measure (the practice history, see practice/practice_history) and weighs a
  measure by the average of its last scores: 90 or more weighs 1x, 75 to under 90 2x, 60 to under 75 3x, 45 to under
  60 4x, under 45 5x; a measure never scored weighs 1x. How many of its last scores are averaged is mine to set (3
  until I change it). A Difficulty flag I set by hand, above 1x, is used instead for its measure. The song is not
  changed: no flag is set, there is nothing to undo and nothing to save.

  Background:
    Given a new song with one guitar track and 8 measures of 4/4 at 120 bpm

  # The bands

  Scenario Outline: a measure whose last 3 scores average <average> weighs <weight>
    Given my scored takes have scored measure 2 at "<scores>"
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, <weight>, 1x, 1x, 1x, 1x, 1x, 1x"

    Examples:
      | scores        | average       | weight |
      | 100, 100, 100 | 100           | 1x     |
      | 90, 90, 90    | 90            | 1x     |
      | 90, 90, 89    | just under 90 | 2x     |
      | 75, 75, 75    | 75            | 2x     |
      | 75, 75, 74    | just under 75 | 3x     |
      | 60, 60, 60    | 60            | 3x     |
      | 60, 60, 59    | just under 60 | 4x     |
      | 45, 45, 45    | 45            | 4x     |
      | 45, 45, 44    | just under 45 | 5x     |
      | 0, 0, 0       | 0             | 5x     |

  Scenario: a measure never scored weighs 1x, beside one that was
    Given my scored takes have scored measure 2 at "50, 50, 50"
    When I start interleaved practice of measures over measures 1 to 4 for 4 turns
    Then interleaved practice's blocks weigh "1x, 4x, 1x, 1x"

  # The scores averaged

  Scenario: the last 3 scores are averaged, and weak measures come up more often, until I change it
    Then interleaved practice's scores averaged is 3
    And interleaved practice's "Weak measures come up more often" is on

  # the scores are given oldest first: with 2 averaged, the last two (80 and 100) average 90
  Scenario Outline: only a measure's last <averaged> scores are averaged
    Given my scored takes have scored measure 2 at "20, 20, 40, 60, 80, 100"
    And I have set interleaved practice's scores averaged to <averaged>
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, <weight>, 1x, 1x, 1x, 1x, 1x, 1x"

    Examples:
      | averaged | average       | weight |
      | 1        | 100           | 1x     |
      | 2        | 90            | 1x     |
      | 3        | 80            | 2x     |
      | 4        | 70            | 3x     |
      | 5        | 60            | 3x     |
      | 6        | just under 54 | 4x     |
      | 10       | just under 54 | 4x     |

  Scenario: a measure scored fewer times than the scores averaged is weighed by the scores it has
    Given my scored takes have scored measure 2 at "50"
    When I start interleaved practice of measures over measures 1 to 4 for 4 turns
    Then interleaved practice's blocks weigh "1x, 4x, 1x, 1x"

  Scenario Outline: from 1 to 10 scores can be averaged, nothing else
    Given I have set interleaved practice's scores averaged to <averaged>
    When I start interleaved practice of measures over measures 1 to 4 for 4 turns
    Then starting is <outcome>

    Examples:
      | averaged | outcome                                                |
      | 0        | refused, saying "Between 1 and 10 scores are averaged." |
      | 1        | accepted                                               |
      | 10       | accepted                                               |
      | 11       | refused, saying "Between 1 and 10 scores are averaged." |

  Scenario Outline: with "Weak measures come up more often" <box>, scores <weigh>
    Given my scored takes have scored measure 2 at "30, 30, 30"
    And I have flagged measure 3 as 2x difficult
    And I have turned interleaved practice's "Weak measures come up more often" <box>
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "<weights>"

    Examples:
      | box | weigh        | weights                        |
      | on  | weigh        | 1x, 5x, 2x, 1x, 1x, 1x, 1x, 1x |
      | off | do not weigh | 1x, 1x, 2x, 1x, 1x, 1x, 1x, 1x |

  # A flag set by hand

  # a flag of 1x is no flag: the scores weigh the measure
  Scenario Outline: a measure flagged <flag> by hand whose scores would weigh it <by its scores> weighs <weight>
    Given my scored takes have scored measure 2 at "<scores>"
    And I have flagged measure 2 as <flag> difficult
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, <weight>, 1x, 1x, 1x, 1x, 1x, 1x"

    Examples:
      | scores     | by its scores | flag | weight |
      | 30, 30, 30 | 5x            | 2x   | 2x     |
      | 95, 95, 95 | 1x            | 4x   | 4x     |
      | 30, 30, 30 | 5x            | 1x   | 5x     |

  Scenario: automatic weights leave the song as it is
    Given my scored takes have scored measure 2 at "30, 30, 30"
    And I have saved the song as a TuxGuitar file
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 5x, 1x, 1x, 1x, 1x, 1x, 1x"
    And measure 2 is flagged 1x difficult
    And the song is not modified

  # Units, the turns and the weight rule see the same weights

  Scenario: a line weighs as its weakest measure
    Given my scored takes have scored measure 5 at "80, 80, 80"
    And my scored takes have scored measure 6 at "95, 95, 95"
    When I start interleaved practice of lines over lines 1 to 2 for 3 turns
    Then interleaved practice's blocks weigh "1x, 2x"

  Scenario: each beat of a weak measure weighs as its measure
    Given my scored takes have scored measure 2 at "80, 80, 80"
    When I start interleaved practice of beats over measures 1 to 2 for 8 turns
    Then interleaved practice's beats weigh "1x, 1x, 1x, 1x, 2x, 2x, 2x, 2x"

  Scenario: in every cycle, a weak measure comes up as many times as its weight, never twice in a row
    Given my scored takes have scored measure 2 at "70, 65, 72"
    And I have set interleaved practice to measures over measures 1 to 4
    When interleaved practice chooses 12 turns, with random seed 1
    Then turns 1 to 6 choose measure 2 three times and measures 1, 3 and 4 once each
    And turns 7 to 12 choose measure 2 three times and measures 1, 3 and 4 once each
    And no two turns in a row choose the same measure

  # the weight rule (see No consecutive repeats) counts a weight from scores as it counts a flag
  Scenario Outline: a session whose automatic weights cannot keep "No consecutive repeats" is refused, saying why
    Given my scored takes have scored measure 1 at "<scores>"
    When I start interleaved practice of measures over measures 1 to 3 for <turns> turns
    Then starting is <outcome>

    Examples:
      | scores     | turns | outcome                                                                                           |
      | 70, 70, 70 | 5     | accepted                                                                                          |
      | 70, 70, 70 | 6     | refused, saying "Measure 1 comes up 3 times in a cycle of 5 turns and would come twice in a row." |
      | 95, 95, 95 | 6     | accepted                                                                                          |

  # a flag set during a session is checked against the weights the next cycles would have, the scores' included
  Scenario: flagging a measure during a session is refused when the automatic weights and the flag together could not be played
    Given my scored takes have scored measure 1 at "80, 80, 80"
    And I have set interleaved practice to measures over measures 1 to 3
    When interleaved practice chooses 8 turns with random seed 1, while I flag measure 2 as 5x difficult during turn 1
    Then the flag is refused, saying "Measure 2 comes up 5 times in a cycle of 8 turns and would come twice in a row."
    And measure 2 is flagged 1x difficult

  # Scores that no longer count: the tab has changed since

  @planned
  Scenario: a score stops counting when its measure's tab has changed since
    Given track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0"
    And my scored takes have scored measure 2 at "30, 30, 30"
    And I have changed track 1's note on m2b2 string 2 to fret 3
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 1x, 1x, 1x, 1x, 1x, 1x, 1x"

  @planned
  Scenario: a tab changed, then changed back by undo, counts its scores again
    Given track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0"
    And my scored takes have scored measure 2 at "30, 30, 30"
    And I have changed track 1's note on m2b2 string 2 to fret 3
    And I have undone it
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 5x, 1x, 1x, 1x, 1x, 1x, 1x"

  # the scores stay with the measure number: after a measure is inserted before it, another tab stands there
  @planned
  Scenario: a measure inserted before a scored measure stops its scores counting
    Given track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0"
    And my scored takes have scored measure 2 at "30, 30, 30"
    And I have inserted 1 measure before measure 1
    When I start interleaved practice of measures over measures 1 to 9 for 9 turns
    Then interleaved practice's blocks weigh "1x, 1x, 1x, 1x, 1x, 1x, 1x, 1x, 1x"

  @planned
  Scenario: a score newer than the change counts alone
    Given track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0"
    And my scored takes have scored measure 2 at "30, 30, 30"
    And I have changed track 1's note on m2b2 string 2 to fret 3
    And my scored takes have scored measure 2 at "80"
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 2x, 1x, 1x, 1x, 1x, 1x, 1x"

  @planned
  Scenario: scores against a tab track that is gone do not count
    Given I have added a guitar track named "Lead"
    And my scored takes have scored measure 2 at "30, 30, 30" against track 2
    And I have removed track 2
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 1x, 1x, 1x, 1x, 1x, 1x, 1x"

  # From a take to the next session

  @planned
  Scenario: a take I score weighs its measures in the session I start next
    Given track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes
    And I have recorded from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1 without m2b1's and m2b2's notes
    When I start interleaved practice of measures over measures 1 to 8 for 8 turns
    Then interleaved practice's blocks weigh "1x, 4x, 1x, 1x, 1x, 1x, 1x, 1x"
