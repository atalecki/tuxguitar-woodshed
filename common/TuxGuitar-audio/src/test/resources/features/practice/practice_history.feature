@practice-workflow @practice-history
Feature: Practice history
  To see whether my practice works, TuxGuitar remembers for each song how my scored takes scored each measure, and
  which measures I practised, for how long and at what tempo. It keeps this in its own folder, not in the song and not
  beside it: practising never changes the song. A song is known by an id that TuxGuitar writes into its TuxGuitar
  file when I save it, and by where its file is until then. Interleaved practice weighs the measures by it (see
  practice/automatic_weights), and Progress shows it: a map of the song, each measure by how well I play it now, and
  a trend by day of the score, the tempo practised and the minutes.

  Background:
    Given a new song with one guitar track and 8 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m4: h 1:3, h 1:0"

  # What a scored take leaves

  @planned
  Scenario: a scored take leaves a score for each of its measures that has notes
    Given I am set to record track 2 and score my takes with the Test Detector
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 without m2b1's and m2b2's notes
    Then the practice history's scores read "m1: 100 | m2: 50 | m4: 100"
    And the practice history's last score of measure 2 reads "50 at 100%, against track 1, Normal"

  @planned
  Scenario: a score remembers the tempo its take was played at
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have set the Percentage of Tempo to 80
    When I record from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1
    Then the practice history's last score of measure 2 reads "100 at 80%, against track 1, Normal"

  @planned
  Scenario: each pass of a loop recording leaves its own scores
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have set the Loop Range to measures 1 to 2 and turned on Play looped
    When I record from measure 1 beat 1 for 2 passes while the player plays the notes of track 1 on the first pass and the notes of track 1 without m1b1's note on the second
    Then the practice history's scores read "m1: 75, 100 | m2: 100, 100"

  @planned
  Scenario: scoring a take again leaves another score
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have recorded from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1
    When I score take 1 of track 2 against track 1
    Then the practice history's scores read "m1: 100, 100 | m2: 100, 100"

  @planned
  Scenario: a take that is not scored leaves no score
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have recorded from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1
    And I have turned off scoring my takes
    When I record from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1 without m1b1's note
    Then the practice history's scores read "m1: 100 | m2: 100"

  # I played it: taking the score out of the song does not take it out of the history
  @planned
  Scenario Outline: <taking it back> leaves the take's scores in the practice history
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have recorded from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1 without m2b1's and m2b2's notes
    When I <take it back>
    Then the practice history's scores read "m1: 100 | m2: 50"

    Examples:
      | taking it back                    | take it back              |
      | undoing the score                 | undo                      |
      | undoing the score and the take    | undo twice                |
      | deleting the scored take          | delete take 1 of track 2  |

  @planned
  Scenario: redoing a score does not count it twice
    Given I am set to record track 2 and score my takes with the Test Detector
    And I have recorded from measure 1 beat 1 to the end of measure 2 while the player plays the notes of track 1 without m2b1's and m2b2's notes
    And I have undone
    When I redo
    Then the practice history's scores read "m1: 100 | m2: 50"

  # What counts as practised: the measures of a session's turns and of a recorded take, as long as they sounded
  # (a measure of 4/4 at 120 bpm lasts 2 seconds)

  @planned
  Scenario Outline: a session's turns count the measures they play, at the tempo they sound at
    Given I have set interleaved practice to measures over measures 1 to 1
    And I have set interleaved practice's tempo to <tempo>
    And I have set interleaved practice's plays per turn to <plays>
    When I practise 1 turn
    Then the practice history's practice reads "<practice>"

    Examples:
      | tempo  | plays | practice           |
      | 100%   | 1     | m1: 2.0 s at 100%  |
      | 100%   | 3     | m1: 6.0 s at 100%  |
      | 50%    | 1     | m1: 4.0 s at 50%   |
      | 60 bpm | 1     | m1: 4.0 s at 50%   |
      | 150%   | 3     | m1: 4.0 s at 150%  |

  @planned
  Scenario: every measure of a turn's unit counts
    Given I have set interleaved practice to lines over lines 1 to 1, with lines of 4 measures
    When I practise 1 turn
    Then the practice history's practice reads "m1: 2.0 s at 100%, m2: 2.0 s at 100%, m3: 2.0 s at 100%, m4: 2.0 s at 100%"

  # a turn of a beat plays the beat and its joint: each counts for its own measure, as long as it sounded
  @planned
  Scenario: a turn of a beat counts the beat and its joint
    Given I have set interleaved practice to beats over measures 1 to 1
    And I have set interleaved practice's units per block to 4
    When I practise 1 turn
    Then the practice history's practice reads "m1: 2.0 s at 100%, m2: 0.5 s at 100%"

  # the Count In (2 seconds before each turn) and the breaks (30 seconds) are not practice: two turns of 1 minute
  @planned
  Scenario: the Count In and the breaks of a timed session do not count
    Given I have set interleaved practice to measures over measures 1 to 1
    And I have turned interleaved practice's "Count In before each turn" off
    And I have set interleaved practice's interval clock to turns of 1 minute, breaks of 30 seconds and a session of 2 minutes
    When I practise the session
    Then the practice history's practice reads "m1: 120.0 s at 100%"

  @planned
  Scenario: a click-up counts each step's measures at the step's tempo
    Given I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    When I practise interleaved click-up
    Then the practice history's practice reads "m1: 4.0 s at 50%, m1: 2.0 s at 100%"

  @planned
  Scenario: a measure cut short by Stop does not count
    Given I have set interleaved practice to lines over lines 1 to 1, with lines of 4 measures
    When I practise 1 turn and stop at turn 1's first measure beat 3
    Then the practice history's practice reads ""

  @planned
  Scenario: the measures a turn finished before Stop count
    Given I have set interleaved practice to lines over lines 1 to 1, with lines of 4 measures
    When I practise 1 turn and stop at measure 3 beat 2
    Then the practice history's practice reads "m1: 2.0 s at 100%, m2: 2.0 s at 100%"

  # Play after Pause plays the paused turn again from its Count In: the measure paused in counts once, when it ends
  @planned
  Scenario: a measure paused in counts once it has played through
    Given I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn live, pausing during turn 1 and playing again
    Then the practice history's practice reads "m1: 2.0 s at 100%"

  @planned
  Scenario Outline: a recorded take counts the measures it recorded, at the tempo recorded at
    Given I have added an audio track recording input channel 1
    And I have armed track 2
    And I have set the Percentage of Tempo to <percent>
    And I have turned Count In on
    When I record from measure 1 beat 1 to the end of measure 2
    Then the practice history's practice reads "<practice>"

    Examples:
      | percent | practice                             |
      | 100     | m1: 2.0 s at 100%, m2: 2.0 s at 100% |
      | 80      | m1: 2.5 s at 80%, m2: 2.5 s at 80%   |

  @planned
  Scenario: each pass of a loop recording counts
    Given I have added an audio track recording input channel 1
    And I have armed track 2
    And I have set the Loop Range to measures 1 to 2 and turned on Play looped
    When I record from measure 1 beat 1 for 2 passes
    Then the practice history's practice reads "m1: 4.0 s at 100%, m2: 4.0 s at 100%"

  # playing is not practising: only sessions and recorded takes count
  @planned
  Scenario Outline: <playing> does not count as practice
    Given I have set interleaved practice to measures over measures 1 to 1
    And I have practised 1 turn
    And I have <set>
    When I play the song from measure 1 beat 1 <how far>
    Then the practice history's practice reads "m1: 2.0 s at 100%"

    Examples:
      | playing                        | set                                                            | how far                |
      | playing the song               | turned Count In on                                             | to measure 3 beat 1    |
      | playing a loop                 | set the Loop Range to measures 1 to 2 and turned on Play looped | for 2 passes           |
      | playing in Training Mode       | turned Training Mode on                                        | for 2 passes           |
      | playing at 50% of the tempo    | set the Percentage of Tempo to 50                              | to measure 3 beat 1    |

  @planned
  Scenario: exporting audio does not count as practice
    Given I have set interleaved practice to measures over measures 1 to 1
    And I have practised 1 turn
    When I export the song as audio
    Then the practice history's practice reads "m1: 2.0 s at 100%"

  @planned
  Scenario: practising leaves the song as it was
    Given I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn
    Then the practice history's practice reads "m1: 2.0 s at 100%"
    And the song is not modified, its practice id aside
    And the undo history is as it was before practising

  # Whose history: the song's id, or where its file is

  Scenario: the history is kept through saving and opening again
    Given my scored takes have scored measure 2 at "50, 55, 58"
    And I have saved the song as the TuxGuitar file "study.tg"
    When I open the file "study.tg"
    Then the practice history's scores read "m2: 58, 55, 50"

  Scenario Outline: the history follows the song's id, wherever its file goes
    Given my scored takes have scored measure 2 at "50, 55, 58"
    And I have saved the song as the TuxGuitar file "study.tg"
    And I have <moved it>
    When I open the file "<file>"
    Then the practice history's scores read "m2: 58, 55, 50"

    Examples:
      | moved it                                           | file     |
      | saved the song as the TuxGuitar file "copy.tg" | copy.tg         |
      | moved the file "study.tg" to "etudes/study.tg" | etudes/study.tg |

  # a file of another format, or a TuxGuitar file saved before there was a practice history, holds no id
  Scenario: a file that holds no id is known by where it is
    Given the song is the file "licks.tg", which holds no id
    And my scored takes have scored measure 2 at "50, 55, 58"
    When I open the file "licks.tg"
    Then the practice history's scores read "m2: 58, 55, 50"

  Scenario: a file that holds no id, moved before it was saved again, has lost its history
    Given the song is the file "licks.tg", which holds no id
    And my scored takes have scored measure 2 at "50, 55, 58"
    And I have moved the file "licks.tg" to "etudes/licks.tg"
    When I open the file "etudes/licks.tg"
    Then the practice history's scores read ""

  Scenario: a file that held no id keeps its history once it is saved, wherever it goes then
    Given the song is the file "licks.tg", which holds no id
    And my scored takes have scored measure 2 at "50, 55, 58"
    And I have saved the song as the TuxGuitar file "study.tg"
    And I have moved the file "study.tg" to "etudes/study.tg"
    When I open the file "etudes/study.tg"
    Then the practice history's scores read "m2: 58, 55, 50"

  Scenario: a song never saved has its history from the first score on
    Given my scored takes have scored measure 2 at "50"
    When my scored takes score measure 3 at "70"
    Then the practice history's scores read "m2: 50 | m3: 70"

  Scenario: each song has its own history
    Given my scored takes have scored measure 2 at "50, 55, 58"
    And I have saved the song as the TuxGuitar file "study.tg"
    When I start a new song
    Then the practice history's scores read ""

  Scenario: the id is saved in a file older versions still open
    Given my scored takes have scored measure 2 at "50"
    When I save the song as a TuxGuitar file
    Then it is saved as file format 2.0
    And a reader of file format 2.0 opens it with 8 measures
    And the saved file holds the song's practice id

  Scenario: a song with no practice history is saved without an id
    When I save the song as a TuxGuitar file
    Then the saved file holds no practice id

  # Progress: the song map

  # each measure by the average of its last scores, as automatic weights count them (the scores averaged: 3)
  @planned
  Scenario: the song map shows each measure's average and band, and the measures never scored
    Given my scored takes have scored measure 1 at "95, 96, 97"
    And my scored takes have scored measure 2 at "20, 50, 55, 58"
    When I read the progress of the song
    Then the song map reads "96 1x, 54 4x, -, -, -, -, -, -"

  @planned
  Scenario: the song map groups the measures under their markers
    Given I have added the marker "Intro" at measure 3
    And I have added the marker "Lick" at measure 5
    And my scored takes have scored measure 4 at "80"
    When I read the progress of the song
    Then the song map reads "-, - | Intro: -, 80 2x | Lick: -, -, -, -"

  @planned
  Scenario: the song map leaves out a score whose tab has changed since
    Given my scored takes have scored measure 2 at "50, 55, 58"
    And I have changed track 1's note on m2b2 string 2 to fret 3
    When I read the progress of the song
    Then the song map reads "-, -, -, -, -, -, -, -"

  @planned
  Scenario: the song map follows the scores averaged
    Given my scored takes have scored measure 2 at "20, 50, 55, 90"
    And I have set interleaved practice's scores averaged to 1
    When I read the progress of the song
    Then the song map reads "-, 90 1x, -, -, -, -, -, -"

  # Progress: the trend by day

  Scenario: a day's score is the average of the scores of that day
    Given on 2026-03-01 my scored takes scored measure 2 at "40, 60"
    And on 2026-03-01 my scored takes scored measure 3 at "80"
    And on 2026-03-03 my scored takes scored measure 2 at "90"
    When I read the progress of measures 1 to 8
    Then the trend reads "2026-03-01: score 60, tempo -, 0.0 min | 2026-03-03: score 90, tempo -, 0.0 min"

  # the tempo of a day is the tempo of its practice, each tempo counted by the time practised at it
  Scenario: a day's minutes are the time practised that day, its tempo the tempo practised at
    Given on 2026-03-01 I practised measure 2 for 90 seconds at 60%
    And on 2026-03-01 I practised measure 3 for 30 seconds at 100%
    And on 2026-03-02 I practised measure 2 for 60 seconds at 80%
    When I read the progress of measures 1 to 8
    Then the trend reads "2026-03-01: score -, tempo 70%, 2.0 min | 2026-03-02: score -, tempo 80%, 1.0 min"

  Scenario Outline: the trend of <measures> counts those measures only
    Given on 2026-03-01 my scored takes scored measure 2 at "40"
    And on 2026-03-01 my scored takes scored measure 5 at "80"
    And on 2026-03-01 I practised measure 2 for 60 seconds at 60%
    And on 2026-03-01 I practised measure 5 for 60 seconds at 100%
    And on 2026-03-02 I practised measure 5 for 30 seconds at 100%
    When I read the progress of <measures>
    Then the trend reads "<trend>"

    Examples:
      | measures        | trend                                                                                         |
      | measures 1 to 8 | 2026-03-01: score 60, tempo 80%, 2.0 min \| 2026-03-02: score -, tempo 100%, 0.5 min          |
      | measures 5 to 8 | 2026-03-01: score 80, tempo 100%, 1.0 min \| 2026-03-02: score -, tempo 100%, 0.5 min         |
      | measures 2 to 2 | 2026-03-01: score 40, tempo 60%, 1.0 min                                                      |
      | measures 3 to 4 |                                                                                               |

  @planned
  Scenario: the progress of the song is the whole song's trend, and a marker's section has its own
    Given I have added the marker "Intro" at measure 1
    And I have added the marker "Lick" at measure 5
    And on 2026-03-01 my scored takes scored measure 2 at "40"
    And on 2026-03-01 my scored takes scored measure 5 at "80"
    When I read the progress of the song
    Then the trend reads "2026-03-01: score 60, tempo -, 0.0 min"
    And the trend of the section "Lick" reads "2026-03-01: score 80, tempo -, 0.0 min"
