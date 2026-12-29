@practice-workflow @click-up @adaptive-click-up
Feature: Adaptive click-up
  To climb the tempo ladder no faster than I can play it, I want interleaved click-up to listen to my takes. With "Adapt
  to my scores" and "Record and score this session" on, every pass is scored as in any session that records, and a step
  whose pass falls below my score to go on is played again, the same sections at the same tempo, until it makes it;
  then the ladder goes on as written. After so many misses in a row the next try plays the same sections one rung
  slower, and making it there takes me straight back up to the step I was stuck on. After each step the player waits
  in silence until its score is in, then plays the next step, or the same one again, after its Count In. With "Adapt
  to my scores" off, interleaved click-up is as it was, recorded or not.

  # measures 1 to 2 from 50% to 100% by 25%: the rungs 50%, 75% and 100%, the steps 1@50%, 1@75%, 1@100%, 1-2@50%,
  # 2@75%, 1-2@100%. "My passes scoring": what each pass scores, in the order played, "-" for a pass with nothing to
  # score, "95 and 80" for a pass on two armed tracks. "The tries": each step played, again "try 2", or "slower at 50%"
  # (see Tries reading). Starting works the tries out against the scores given; it plays nothing.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: h 1:3, h 1:0 | m4: h 1:3, h 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have turned on "Record and score this session"

  # The settings

  Scenario: Adapt to my scores is off, with a score to go on of 90 and 3 misses before a slower try, until I change them
    When I set interleaved click-up to measures over measures 1 to 2
    Then interleaved click-up's "Adapt to my scores" is off
    And interleaved click-up's score to go on is 90, with 3 misses before a slower try

  Scenario Outline: an adaptive click-up whose score to go on or misses lie outside their bounds is refused, saying why
    Given I have armed track 2
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%, adapting to my scores with a score to go on of <bar> and <misses> misses before a slower try
    Then starting is <outcome>

    Examples:
      | bar | misses | outcome                                                              |
      | 49  | 3      | refused, saying "The score to go on is between 50 and 100."          |
      | 50  | 3      | accepted                                                             |
      | 100 | 3      | accepted                                                             |
      | 101 | 3      | refused, saying "The score to go on is between 50 and 100."          |
      | 90  | 0      | refused, saying "Between 1 and 10 misses come before a slower try."  |
      | 90  | 1      | accepted                                                             |
      | 90  | 10     | accepted                                                             |
      | 90  | 11     | refused, saying "Between 1 and 10 misses come before a slower try."  |

  # they take no part while Adapt to my scores is off
  Scenario: with Adapt to my scores off, a score to go on and misses outside their bounds are not refused
    Given I have set interleaved click-up's score to go on to 0, with 0 misses before a slower try
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%
    Then starting is accepted

  Scenario: adapting without "Record and score this session" is refused, a track armed or not, saying why
    Given I have turned off "Record and score this session"
    And I have armed track 2
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%, adapting to my scores with a score to go on of 90 and 3 misses before a slower try
    Then starting is refused, saying "Adapt to my scores needs Record and score this session turned on."

  Scenario: the refusal is said as the language TuxGuitar shows says it
    Given TuxGuitar's language says "Anpassen braucht die Aufnahme der Sitzung." for the message "transport.click-up.refusal.adapt-unrecorded"
    And I have turned off "Record and score this session"
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%, adapting to my scores with a score to go on of 90 and 3 misses before a slower try
    Then starting is refused, saying "Anpassen braucht die Aufnahme der Sitzung."

  # The tries, each decided on the scores of the step just played. Here 2 misses in a row bring a slower try.

  Scenario Outline: <what>
    Given I have armed track 2
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%, adapting to my scores with a score to go on of 90 and 2 misses before a slower try, my passes scoring "<scores>"
    Then interleaved click-up's tries are "<tries>"
    And interleaved click-up has <climbed> its ladder

    Examples:
      | what                                                                        | scores                       | tries                                                                                                                       | climbed     |
      | every step that makes the score to go on goes up the ladder as written      | 95, 90, 100, 92, 99, 90      | 1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100%                                                                              | climbed     |
      | a pass below the score to go on plays its step again                        | 95, 89                       | 1@50%, 1@75%, 1@75% try 2                                                                                                   | not climbed |
      | the step made at last goes on up the ladder                                 | 95, 89, 91                   | 1@50%, 1@75%, 1@75% try 2, 1@100%                                                                                           | not climbed |
      | 2 misses in a row play the step's sections one rung slower                  | 95, 80, 80                   | 1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%                                                                              | not climbed |
      | making it slower goes straight back up to the step that was stuck           | 95, 80, 80, 90               | 1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%, 1@75% try 4                                                                 | not climbed |
      | each 2 misses more go one rung slower again                                 | 95, 95, 80, 80, 80, 80, 95   | 1@50%, 1@75%, 1@100%, 1@100% try 2, 1@100% slower at 75%, 1@100% slower at 75%, 1@100% slower at 50%, 1@100% try 6           | not climbed |
      | never below the ladder's first rung                                         | 95, 80, 80, 80, 80           | 1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%, 1@75% slower at 50%, 1@75% slower at 50%                                     | not climbed |
      | at the first rung a miss just plays the step again                          | 80, 80, 80, 95               | 1@50%, 1@50% try 2, 1@50% try 3, 1@50% try 4, 1@75%                                                                         | not climbed |
      | a pass with nothing to score counts as made                                 | -, -, -, -, -, -             | 1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100%                                                                              | climbed     |
      | the session does not end on its own while the last step misses              | 95, 95, 95, 95, 95, 80, 80   | 1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100%, 1-2@100% try 2, 1-2@100% slower at 75%                                      | not climbed |

  Scenario Outline: a step of 2 passes makes it only when both passes do
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 2, from 50% to 100% by 25%, with 2 passes a step
    And I have turned interleaved click-up's "Adapt to my scores" on
    When I start interleaved click-up as set, my passes scoring "<scores>"
    Then interleaved click-up's tries are "<tries>"

    Examples:
      | scores         | tries                      |
      | 95, 95         | 1@50%, 1@75%               |
      | 95, 80         | 1@50%, 1@50% try 2         |
      | 80, 95         | 1@50%, 1@50% try 2         |
      | 95, 95, 80, 95 | 1@50%, 1@75%, 1@75% try 2  |

  Scenario Outline: with two tracks armed, a pass makes it only when it does on both
    Given I have added an audio track recording input channel 1
    And I have armed track 2
    And I have armed track 3
    When I start interleaved click-up of measures over measures 1 to 2, from 50% to 100% by 25%, adapting to my scores with a score to go on of 90 and 3 misses before a slower try, my passes scoring "<scores>"
    Then interleaved click-up's tries are "<tries>"

    Examples:
      | scores                  | tries                      |
      | 95 and 95, 95 and 95    | 1@50%, 1@75%, 1@100%       |
      | 95 and 95, 95 and 80    | 1@50%, 1@75%, 1@75% try 2  |
      | 95 and 95, 80 and 95    | 1@50%, 1@75%, 1@75% try 2  |

  Scenario: with Adapt to my scores off, a track armed, the steps go as written whatever the scores
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 2, from 50% to 100% by 25%
    When I start interleaved click-up as set, my passes scoring "10, 20, 30"
    Then interleaved click-up's tries are "1@50%, 1@75%, 1@100%, 1-2@50%"

  # Practising it: the gap after each step, the tries played, what TuxGuitar shows. "The output holds 3 steps": the
  # steps played, each try one; live, a step's score is in once the course has decided what follows it

  Scenario: after each step the player waits in silence until its score is in, then plays the next step after its Count In
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing 1 second after each step, while the player plays the notes of track 1
    Then nothing sounds between the end of step 1 and the Count In of step 2 but what rings on
    And step 2 starts with its Count In within 0.1 seconds of step 1's score being in
    And the player stopped by itself once step 2's score was in

  Scenario: while the player waits for a step's score, TuxGuitar reports "Scoring…"
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing 1 second after each step, while the player plays the notes of track 1
    Then TuxGuitar reported between step 1 and step 2 "Scoring…"

  Scenario: live, a step whose pass falls below the score to go on is played again after its Count In, and TuxGuitar says which try it is
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing after each step, while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then the output holds 3 steps, measures "1, 1, 1" at 50%, 50% and 100%
    And TuxGuitar reported during the second step "Step 1 of 2: measure 1 at 50% · try 2 · last: measure 1 75"
    And the practice history's scores read "m1: 100, 100, 75"

  Scenario: live, a slower try says so, at the tempo it plays
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on, with a score to go on of 90 and 1 miss before a slower try
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing after each step, while the player plays pass by pass: the notes of track 1; the notes of track 1 without m1b1's note; the notes of track 1
    Then the output holds 4 steps, measures "1, 1, 1, 1" at 50%, 100%, 50% and 100%
    And TuxGuitar reported during the third step "Step 2 of 2: measure 1 at 100% · slower try at 50% · last: measure 1 75"

  Scenario: offline, the tries are played and scored one after the other, each decided on the step before
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    When I practise interleaved click-up while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then the output holds 3 steps, measures "1, 1, 1" at 50%, 50% and 100%
    And the practice history's scores read "m1: 100, 100, 75"

  Scenario Outline: practising an adaptive click-up without "Record and score this session" is refused at Start, saying why (<how>)
    Given I have turned off "Record and score this session"
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    When I try to practise interleaved click-up <how>
    Then starting is refused, saying "Adapt to my scores needs Record and score this session turned on."
    And interleaved click-up has not started

    Examples:
      | how     |
      | offline |
      | live    |

  Scenario: Pause while the player waits for a score: Play plays the step decided from its Count In
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, pausing while it waits for step 1's score and playing again once it is in, while the player plays the notes of track 1 without m1b1's note
    Then after Play, step 1 sounds again at 50% after a Count In of 4 beats 44100 samples apart

  Scenario: Stop while the player waits for a score ends the session, and the session's takes are kept
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, stopping while it waits for step 1's score, while the player plays the notes of track 1
    And scoring finishes
    Then interleaved click-up has ended
    And track 2's takes read "take 1: m1b1 to m2b1"

  # Repeat step and Previous step move through the ladder, not through the tries, and the misses start again from 0;
  # the try under way when I choose one is neither scored nor decided on
  Scenario: Repeat step during a try plays its step again from its Count In as its first try
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing after each step, choosing Repeat step during the second step played, while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then the steps the output holds started are 1, 1, 1, 2
    And TuxGuitar reported during the third step played "Step 1 of 2: measure 1 at 50% · last: measure 1 75"

  Scenario: Previous step during a try plays the step before it from its Count In, then the ladder goes on from there
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing after each step, choosing Previous step during the third step played, while the player plays pass by pass: the notes of track 1; the notes of track 1 without m1b1's note; the notes of track 1
    Then the steps the output holds started are 1, 2, 2, 1, 2

  Scenario: the session's summary counts each try's passes
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And I have turned interleaved click-up's "Adapt to my scores" on
    And takes are scored in the background
    And I have practised interleaved click-up live, scoring finishing after each step, while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    When scoring finishes
    Then the session's summary reads "Measure 1: 3 passes, average 92, best 100"
