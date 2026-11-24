Feature: Scoring takes in the background
  Hearing and judging a take takes a while, so TuxGuitar scores while I go on working. It reads what scoring needs from
  the song first (the takes, the tab track's notes where they are, the preset), scores that copy, and only then keeps
  the results, as an undo step of their own: what I do meanwhile is never mixed into them. A take I deleted or undid
  meanwhile keeps nothing. While it scores, it says how far it has got; when it cannot score, it says why.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes
    And takes are scored in the background

  Scenario: a recording's takes are kept once scoring finishes, as an undo step after the recording's
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then take 1 of track 2 has no score
    When scoring finishes
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    When I undo
    Then take 1 of track 2 has no score
    And track 2's takes read "take 1: m1b1 to m5b1"

  Scenario: scoring a take again is kept once scoring finishes
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 70 ms late
    And scoring has finished
    And I have set the scoring preset to Strict
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2 reads "score 100: pitch 100, timing 99, length 100; against track 1, Normal"
    When scoring finishes
    Then take 1 of track 2 reads "score 99: pitch 100, timing 96, length 100; against track 1, Strict"

  Scenario: a take deleted while it is scored keeps nothing, and is no undo step
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have deleted take 1 of track 2
    When scoring finishes
    Then track 2 has no takes
    When I undo
    Then take 1 of track 2 has no score

  Scenario: a recording undone while its takes are scored keeps nothing
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have undone
    When scoring finishes
    Then track 2 has no takes
    When I redo
    Then take 1 of track 2 has no score

  Scenario: a tab changed while a take is scored is scored as it was, and the result says the tab has changed since
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have changed track 1's note on m2b2 string 2 to fret 3
    When scoring finishes
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal; the tab has changed in measure 2 since"

  Scenario: the preset chosen while a take is scored does not change its result
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 70 ms late
    And I have set the scoring preset to Strict
    When scoring finishes
    Then take 1 of track 2 reads "score 100: pitch 100, timing 99, length 100; against track 1, Normal"

  # How far it has got

  Scenario: scoring a recording's takes says which take it is on and how far it has got, then the score kept last
    Given takes are scored at once
    And I have set the Loop Range to measures 1 to 2 and turned on Play looped
    When I record from measure 1 beat 1 for 2 passes while the player plays the notes of track 1
    Then the scoring progress read "Scoring take 1… 0%, Scoring take 1… 25%, Scoring take 2… 50%, Scoring take 2… 75%, Scored take 2: 100"

  Scenario: scoring that keeps nothing says nothing at the end
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have deleted take 1 of track 2
    When scoring finishes
    Then the scoring progress reads ""

  Scenario: before anything is scored the scoring progress says nothing
    Then the scoring progress reads ""
