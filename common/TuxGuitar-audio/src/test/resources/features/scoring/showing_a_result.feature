Feature: Showing a take's result
  The Results window shows a take's result: its score and sub-scores, its tuning, how many notes were right, a wrong
  pitch, missed, early, late or short, how many extra notes I played, and a row per measure the take covers (choosing one
  takes the caret there). While it is open, the tab's notes are coloured by their verdict, and the note under the caret
  says its verdict in the same words as the verdict reading. Where the tab has changed since scoring, a row says so and
  no note is coloured. The window shows the take scored last; Tools offers the latest result in the song.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes

  # The summary and the rows

  Scenario: the result's summary
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 100 ms late and an A4 at m2b3 +100 ms for an eighth
    Then the result of take 1 of track 2 shows "score 96: pitch 100, timing 97, length 100; in tune; right 15, wrong pitch 0, missed 0, early 0, late 1, short 0, extra 1"

  Scenario Outline: what each verdict counts as
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 <played>
    Then the counts of take 1 of track 2 read "<counts>"

    Examples:
      | played                                       | counts                                                                  |
      | as written                                   | right 16, wrong pitch 0, missed 0, early 0, late 0, short 0, extra 0    |
      | with m1b2's note at fret 1                   | right 15, wrong pitch 1, missed 0, early 0, late 0, short 0, extra 0    |
      | without m1b4's note                          | right 15, wrong pitch 0, missed 1, early 0, late 0, short 0, extra 0    |
      | with m1b2's note 100 ms early                | right 15, wrong pitch 0, missed 0, early 1, late 0, short 0, extra 0    |
      | with m1b2's note held for 250 ms             | right 15, wrong pitch 0, missed 0, early 0, late 0, short 1, extra 0    |
      | with m1b2's note 100 ms late and held for 250 ms | right 15, wrong pitch 0, missed 0, early 0, late 1, short 1, extra 0 |
      | and an A4 at m2b3 +100 ms for an eighth      | right 16, wrong pitch 0, missed 0, early 0, late 0, short 0, extra 1    |

  Scenario: a ghost note left out counts as nothing
    Given track 1's note on m1b2 string 1 has a ghost note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note left out
    Then the counts of take 1 of track 2 read "right 15, wrong pitch 0, missed 0, early 0, late 0, short 0, extra 0"

  Scenario: a row per measure the take covers, with its score
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 without m3b1's note on string 4
    Then the rows of take 1 of track 2 read "m1: 100, m2: 100, m3: 83, m4: 100"

  Scenario: a measure whose tab has changed since scoring says so in its row
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I change track 1's note on m2b2 string 2 to fret 3
    Then the rows of take 1 of track 2 read "m1: 100, m2: changed since scoring, m3: 100, m4: 100"
    And the result of take 1 of track 2 says the tab has changed since scoring

  Scenario: a result whose tab has not changed does not say so
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then the result of take 1 of track 2 does not say the tab has changed since scoring

  Scenario: choosing a row takes the caret to that measure of the tab track
    When I record from measure 2 beat 1 to measure 4 beat 1 while the player plays the notes of track 1
    Then the row of measure 3 of take 1 of track 2 goes to measure 3 of track 1

  # The colours of the tab's notes

  Scenario Outline: a note's colour says its verdict: green right, amber early, late or short, red a wrong pitch or missed
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 <played>
    Then the colour of track 1's note on m1b2 string 1 in take 1 of track 2's result is <colour>

    Examples:
      | played                               | colour |
      | as written                           | green  |
      | with m1b2's note 100 ms late         | amber  |
      | with m1b2's note 100 ms early        | amber  |
      | with m1b2's note held for 250 ms     | amber  |
      | with m1b2's note at fret 1           | red    |
      | without m1b2's note                  | red    |

  Scenario: a ghost note left out has no colour
    Given track 1's note on m1b2 string 1 has a ghost note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note left out
    Then the colour of track 1's note on m1b2 string 1 in take 1 of track 2's result is none

  Scenario: a dead note played on time is green
    Given track 1's note on m1b2 string 1 has a dead note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note as a 300 Hz tone for 30 ms
    Then the colour of track 1's note on m1b2 string 1 in take 1 of track 2's result is green

  Scenario: the notes of a measure whose tab has changed since scoring have no colour, the others keep theirs
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I change track 1's note on m2b2 string 2 to fret 3
    Then the colour of track 1's note on m2b1 string 2 in take 1 of track 2's result is none
    And the colour of track 1's note on m1b2 string 1 in take 1 of track 2's result is green

  Scenario: a note outside the take, or of another track, has no colour
    Given I have added a guitar track named "Lead"
    And track 3 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5"
    When I record from measure 2 beat 1 to measure 4 beat 1 while the player plays the notes of track 1
    Then the colour of track 1's note on m1b2 string 1 in take 1 of track 2's result is none
    And the colour of track 3's note on m1b2 string 1 in take 1 of track 2's result is none

  # The note under the caret

  Scenario Outline: the note under the caret says its verdict in the verdict reading's words
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 <played>
    Then the verdict shown for track 1's note on m1b2 string 1 in take 1 of track 2's result reads "<shown>"

    Examples:
      | played                                       | shown                       |
      | as written                                   | m1b2 1:2: right             |
      | with m1b2's note 100 ms late                 | m1b2 1:2: late 100 ms       |
      | with m1b2's note at fret 1                   | m1b2 1:2: wrong pitch (played F4) |
      | with m1b2's note 100 ms late and held for 250 ms | m1b2 1:2: late 100 ms, short 50% |

  Scenario: a note the result does not have shows no verdict, one whose measure changed says so
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I change track 1's note on m2b2 string 2 to fret 3
    Then the verdict shown for track 1's note on m2b2 string 2 in take 1 of track 2's result reads "m2b2 2:3: changed since scoring"
    And the verdict shown for track 1's note on m1b2 string 2 in take 1 of track 2's result reads ""

  # Which result

  Scenario: the latest result is the take scored last
    Given the clock read 2026-11-23 10:15 when I recorded from measure 1 beat 1 to measure 3 beat 1 while the player plays the notes of track 1
    And the clock read 2026-11-23 10:20 when I recorded from measure 3 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then the latest result is take 2 of track 2
    When I undo
    Then the latest result is take 1 of track 2

  Scenario: a song without a scored take has no latest result
    Given I have turned off scoring my takes
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then the song has no latest result

  Scenario: the result of a take deleted since is gone
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I delete take 1 of track 2
    Then the result of take 1 of track 2 is gone
