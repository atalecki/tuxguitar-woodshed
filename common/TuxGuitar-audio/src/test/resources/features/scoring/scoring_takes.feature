Feature: Scoring takes against the tab
  When I have turned on scoring my takes, every take a recording makes is compared with a tab track: TuxGuitar hears
  the notes I played and gives each note of the tab a verdict (right, early or late, short, wrong pitch,
  missed), counts the notes I played that the tab does not have (extra notes), and gives the take a score from 0 to
  100. Which tab track it compares with is asked once per recording. The result is part of the song: it is saved,
  undoable, and replaced when I score the take again.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes

  # Turning it on, and which tab track

  Scenario: with scoring off, a recording makes takes without scores
    Given I have turned off scoring my takes
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then track 2's takes read "take 1: m1b1 to m5b1"
    And take 1 of track 2 has no score

  Scenario: with one tab track, the take is scored against it without asking
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then TuxGuitar did not ask which track to score against
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: with several tab tracks, TuxGuitar asks once per recording, offering the tab tracks only
    Given I have added a guitar track named "Lead"
    And I have added a drum track
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then TuxGuitar asked once which track to score against, offering "track 1: Track 1, track 3: Lead", track 1 chosen first
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: the question offers the track I chose last
    Given I have added a guitar track named "Lead"
    And I have recorded from measure 1 beat 1 to measure 2 beat 1, scored against track 3
    When I record from measure 1 beat 1 to measure 2 beat 1 while the player plays the notes of track 1
    Then TuxGuitar asked once which track to score against, offering "track 1: Track 1, track 3: Lead", track 3 chosen first

  Scenario: declining the question keeps the takes, unscored
    Given I have added a guitar track named "Lead"
    And I will decline the question which track to score against
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then track 2's takes read "take 1: m1b1 to m5b1"
    And take 1 of track 2 has no score

  Scenario: a loop recording asks once and scores each pass's take on its own
    Given I have added a guitar track named "Lead"
    And I have set the Loop Range to measures 1 to 2 and turned on Play looped
    When I record from measure 1 beat 1 for 2 passes while the player plays the notes of track 1 on the first pass and the notes of track 1 without m1b1's note on the second
    Then TuxGuitar asked once which track to score against, offering "track 1: Track 1, track 3: Lead", track 1 chosen first
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 2 of track 2's verdicts read "m1b1 1:0 missed, m1b2 1:2 right, m1b3 1:3 right, m1b4 1:5 right, m2b1 2:0 right, m2b2 2:1 right, m2b3 2:3 right, m2b4 1:0 right"

  Scenario: a song without a tab track refuses to score, saying why
    Given track 2 has a take of a constant level of 0.4 from measure 1 beat 1 to measure 2 beat 1
    And I have removed track 1
    When I score take 1 of track 1
    Then the action is refused, saying "There is no tab track to score against."

  Scenario: a tab track with no notes where the take is refuses to score, saying why
    Given track 2 has a take of a constant level of 0.4 from measure 1 beat 1 to measure 2 beat 1
    And I have removed the notes of measure 1 of track 1
    When I score take 1 of track 2 against track 1
    Then the action is refused, saying "Track 1 has no notes where take 1 is."

  # Verdicts and the score

  Scenario: playing the tab as written scores 100, measure by measure too
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 1 of track 2's measures read "m1: 100, m2: 100, m3: 100, m4: 100"
    And take 1 of track 2 has no extra notes

  Scenario Outline: a note early or late (Normal)
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note <offset>
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2 reads "<reading>"
    And take 1 of track 2's extra notes read "<extras>"

    Examples:
      | offset         | verdict         | reading                                                                  | extras                  |
      | 50 ms late     | right           | score 100: pitch 100, timing 100, length 100; against track 1, Normal     | none                    |
      | 50 ms early    | right           | score 100: pitch 100, timing 100, length 100; against track 1, Normal     | none                    |
      | 100 ms late    | late 100 ms     | score 99: pitch 100, timing 97, length 100; against track 1, Normal       | none                    |
      | 100 ms early   | early 100 ms    | score 99: pitch 100, timing 97, length 100; against track 1, Normal       | none                    |
      | 150 ms late    | late 150 ms     | score 98: pitch 100, timing 94, length 100; against track 1, Normal       | none                    |
      | 160 ms late    | missed          | score 91: pitch 94, timing 94, length 94; against track 1, Normal         | F#4 at m1b2 +160 ms     |

  Scenario Outline: how strict each preset is about the same note 70 ms late
    Given I have set the scoring preset to <preset>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 70 ms late
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2 reads "<reading>"

    Examples:
      | preset  | verdict    | reading                                                                 |
      | Relaxed | right      | score 100: pitch 100, timing 100, length 100; against track 1, Relaxed   |
      | Normal  | late 70 ms | score 100: pitch 100, timing 99, length 100; against track 1, Normal     |
      | Strict  | late 70 ms | score 99: pitch 100, timing 96, length 100; against track 1, Strict      |

  Scenario: a wrong note is a wrong pitch, scores nothing, and is not also an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note at fret 1
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "wrong pitch (played F4)"
    And take 1 of track 2 reads "score 94: pitch 94, timing 94, length 94; against track 1, Normal"
    And take 1 of track 2 has no extra notes

  Scenario: a note not played is missed
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 without m1b4's note
    Then the verdict of m1b4 1:5 in take 1 of track 2 reads "missed"
    And take 1 of track 2 reads "score 94: pitch 94, timing 94, length 94; against track 1, Normal"

  Scenario: a note the tab does not have is an extra note, and costs half a note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and an A4 at m2b3 +100 ms for an eighth
    Then take 1 of track 2's extra notes read "A4 at m2b3 +100 ms"
    And take 1 of track 2 reads "score 97: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario Outline: how long a note is held (Normal, a quarter note: 500 ms)
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note held for <held>
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2 reads "<reading>"

    Examples:
      | held   | verdict    | reading                                                              |
      | 375 ms | right      | score 100: pitch 100, timing 100, length 100; against track 1, Normal |
      | 625 ms | right      | score 100: pitch 100, timing 100, length 100; against track 1, Normal |
      | 250 ms | short 50%  | score 100: pitch 100, timing 100, length 98; against track 1, Normal  |
      | 900 ms | right      | score 100: pitch 100, timing 100, length 100; against track 1, Normal |

  Scenario: a chord is scored note by note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 without m3b1's note on string 4
    Then take 1 of track 2's verdicts for measure 3 read "m3b1 6:0 right, m3b1 5:2 right, m3b1 4:2 missed, m3b1 3:1 right, m3b1 2:0 right, m3b1 1:0 right"
    And take 1 of track 2's measures read "m1: 100, m2: 100, m3: 83, m4: 100"
    And take 1 of track 2 reads "score 94: pitch 94, timing 94, length 94; against track 1, Normal"

  Scenario: a guitar tuned flat all over is judged against its own tuning, and told
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1, 20 cents flat
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 1 of track 2's tuning reads "about 20 cents flat"

  Scenario Outline: one note out of tune with the others
    Given I have set the scoring preset to <preset>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 40 cents sharp
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2's tuning reads "in tune"

    Examples:
      | preset | verdict                          |
      | Normal | right                            |
      | Strict | wrong pitch (played F#4 +40 cents) |

  Scenario: at 50% Percentage of Tempo the windows stay in milliseconds and lengths follow the tempo heard
    Given I have set Percentage of Tempo to 50
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 100 ms late and held for 600 ms
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "late 100 ms, short 60%"

  Scenario: only the measures the take covers are scored
    When I record from measure 2 beat 1 to measure 4 beat 1 while the player plays the notes of track 1
    Then take 1 of track 2's measures read "m2: 100, m3: 100"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a note played during the Count In is not an extra note
    Given I have turned on Count In
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays an A4 on the third Count In click for an eighth, then the notes of track 1
    Then take 1 of track 2 has no extra notes

  Scenario: across a repeat, each pass is scored against what it played
    Given measures 1 to 2 are repeated once
    When I record from measure 1 beat 1 until the song ends while the player plays the notes of track 1 on the first pass and the notes of track 1 with m2b1's note at fret 1 on the second
    Then track 2's takes read "take 2: m1b1 to m5b1, take 1: m1b1 to m3b1"
    And take 1 of track 2's measures read "m1: 100, m2: 100"
    And the verdict of m2b1 2:0 in take 2 of track 2 reads "wrong pitch (played C4)"

  Scenario: a chord's notes are judged short by its longest-heard note, as its top strings fade first
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m3b1's note on string 1 held for 300 ms
    Then take 1 of track 2's verdicts for measure 3 read "m3b1 6:0 right, m3b1 5:2 right, m3b1 4:2 right, m3b1 3:1 right, m3b1 2:0 right, m3b1 1:0 right"

  Scenario: a chord whose every note is cut short is short
    Given track 1 holds "m1: w 6:0 5:2 4:2 3:1 2:0 1:0"
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b1's note held for 500 ms
    Then take 1 of track 2's verdicts for measure 1 read "m1b1 6:0 short 25%, m1b1 5:2 short 25%, m1b1 4:2 short 25%, m1b1 3:1 short 25%, m1b1 2:0 short 25%, m1b1 1:0 short 25%"

  # Overtones: a note heard above a louder one sounding

  Scenario Outline: a quieter note an octave, an octave and a fifth or two octaves above a louder note sounding is an overtone, not an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet <note> at m2b4 +20 ms for an eighth
    Then take 1 of track 2 has no extra notes
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

    Examples:
      | note |
      | E5   |
      | B5   |
      | E6   |

  Scenario: a quieter note at another interval above a louder note sounding is an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet F5 at m2b4 +20 ms for an eighth
    Then take 1 of track 2's extra notes read "F5 at m2b4 +20 ms"

  Scenario: a note an octave above a note no louder is an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and an E5 at m2b4 +20 ms for an eighth
    Then take 1 of track 2's extra notes read "E5 at m2b4 +20 ms"

  Scenario: a note an octave above a louder note that has stopped sounding is an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet F#5 at m1b3 +20 ms for an eighth
    Then take 1 of track 2's extra notes read "F#5 at m1b3 +20 ms"

  # the trade-off of ignoring overtones
  Scenario: a stray note played exactly an octave above a louder note sounding is not caught
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet E5 at m1b1 +100 ms for an eighth
    Then take 1 of track 2 has no extra notes

  Scenario: a note the tab has is never taken for an overtone, even an octave above a louder one
    Given track 1 holds "m1: w 4:2 1:0 | m2: w 1:2 | m3: w 1:3 | m4: w 1:5"
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b1's note on string 1 quiet
    Then take 1 of track 2's verdicts for measure 1 read "m1b1 4:2 right, m1b1 1:0 right"

  # Ghosts: a note heard an octave below a louder one sounding (the real detector hears one under a low string)

  Scenario: a quieter note an octave below a louder note sounding is a ghost, not an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet E3 at m2b4 +20 ms for an eighth
    Then take 1 of track 2 has no extra notes
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a quieter note two octaves below a louder note sounding is an extra note
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet E2 at m2b4 +20 ms for an eighth
    Then take 1 of track 2's extra notes read "E2 at m2b4 +20 ms"

  Scenario: a tab note heard only as a ghost an octave below a louder note is missed, not a wrong pitch
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m3b1's note on string 1 as E1 and quiet
    Then take 1 of track 2's verdicts for measure 3 read "m3b1 6:0 right, m3b1 5:2 right, m3b1 4:2 right, m3b1 3:1 right, m3b1 2:0 right, m3b1 1:0 missed"
    And take 1 of track 2 has no extra notes

  # the trade-off of ignoring ghosts
  Scenario: a stray note played exactly an octave below a louder note sounding is not caught
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 and a quiet E3 at m1b1 +100 ms for an eighth
    Then take 1 of track 2 has no extra notes

  # When the notes start: where TuxGuitar plays them

  Scenario: a measure of swung eighths, played as TuxGuitar plays it, is all on time
    Given track 1 holds "m1: e 1:0, e 1:2, e 1:3, e 1:5, e 1:3, e 1:2, e 1:0, e 1:2"
    And measure 1 has a triplet feel of eighths
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes TuxGuitar plays for track 1
    Then take 1 of track 2's verdicts for measure 1 read "m1b1 1:0 right, m1b1.5 1:2 right, m1b2 1:3 right, m1b2.5 1:5 right, m1b3 1:3 right, m1b3.5 1:2 right, m1b4 1:0 right, m1b4.5 1:2 right"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a chord strummed down, played as TuxGuitar plays it, is all on time
    Given track 1's beat m3b1 is strummed down
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes TuxGuitar plays for track 1
    Then take 1 of track 2's verdicts for measure 3 read "m3b1 6:0 right, m3b1 5:2 right, m3b1 4:2 right, m3b1 3:1 right, m3b1 2:0 right, m3b1 1:0 right"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  # The fine pitch: a note detector that gives only the contour (thirds of a semitone), read finely from the take

  Scenario: a take played 20 cents flat and heard by the contour reads about 20 cents flat, its notes pitched finely
    Given the note detector is the Test Detector hearing by the contour
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1, 20 cents flat
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 1 of track 2's tuning reads "about 20 cents flat"
    And take 1 of track 2's played notes in measure 1 read "E4 fine, F#4 fine, G4 fine, A4 fine"

  Scenario Outline: one note 40 cents sharp, heard by the contour, is read 40 cents sharp
    Given the note detector is the Test Detector hearing by the contour
    And I have set the scoring preset to <preset>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 40 cents sharp
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2's tuning reads "in tune"

    Examples:
      | preset | verdict                            |
      | Normal | right                              |
      | Strict | wrong pitch (played F#4 +40 cents) |

  Scenario: the notes of a chord, heard by the contour, keep the contour's pitch
    Given the note detector is the Test Detector hearing by the contour
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then take 1 of track 2's played notes in measure 3 read "E2 contour, B2 contour, E3 contour, G#3 contour, B3 contour, E4 contour"
    And take 1 of track 2's played notes in measure 4 read "G4 fine, E4 fine"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario Outline: a bend and a vibrato heard by the contour are judged by the fine pitch moment by moment
    Given the note detector is the Test Detector hearing by the contour
    And track 1's note on m1b2 string 1 has <effect>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note <played>
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"

    Examples:
      | effect      | played                                  | verdict                                |
      | a full bend | bent up 2 semitones over its first half | right                                  |
      | a full bend | bent up 1 semitone over its first half  | wrong pitch (bent to G4, expected G#4) |
      | vibrato     | with a vibrato of 40 cents either way   | right                                  |

  # Tab effects

  Scenario Outline: tab effects are scored by their own rules
    Given track 1's note on m1b2 string 1 has <effect>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note <played>
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2's extra notes read "<extras>"

    Examples:
      | effect                              | played                                     | verdict                                | extras |
      | a dead note                         | as a 300 Hz tone for 30 ms                 | right                                  | none   |
      | a ghost note                        | left out                                   | not scored                             | none   |
      | a ghost note                        | as written                                 | right                                  | none   |
      | palm mute                           | held for 100 ms                            | right                                  | none   |
      | staccato                            | held for 250 ms                            | right                                  | none   |
      | staccato                            | held for 490 ms                            | right                                  | none   |
      | let ring                            | held for 1500 ms                           | right                                  | none   |
      | a full bend                         | bent up 2 semitones over its first half    | right                                  | none   |
      | a full bend                         | bent up 1 semitone over its first half     | wrong pitch (bent to G4, expected G#4) | none   |
      | a slide                             | gliding up to fret 3 over its last half    | right                                  | none   |
      | vibrato                             | with a vibrato of 40 cents either way      | right                                  | none   |
      | a full bend and vibrato             | bent up 2 semitones over its first half and with a vibrato of 60 cents either way | right | none |
      | a full bend and vibrato             | bent up 1 semitone over its first half and with a vibrato of 60 cents either way  | wrong pitch (bent to G4, expected G#4) | none |
      | a trill with fret 3                | as F#4 and G4 in turn, in sixteenths       | right                                  | none   |
      | a trill with fret 3                 | as F#4 only                                | wrong pitch (trill without G4)         | none   |
      | tremolo picking                     | as F#4 in sixteenths                       | right                                  | none   |
      | a hammer-on                         | as written                                 | right                                  | none   |

  Scenario Outline: a grace note is a note of its own, with twice the timing windows
    Given track 1's note on m1b2 string 1 has a grace note at fret 4 before it
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's grace note <offset>
    Then the verdict of m1b2 grace 1:4 in take 1 of track 2 reads "<verdict>"
    And the verdict of m1b2 1:2 in take 1 of track 2 reads "right"

    Examples:
      | offset      | verdict     |
      | 80 ms late  | right       |
      | 150 ms late | late 150 ms |

  Scenario: a tied note is not played again; it lengthens the note it continues
    Given track 1 holds "m1: h 1:0, h 1:0 tied | m2: w 1:2 | m3: w 1:3 | m4: w 1:5"
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    Then take 1 of track 2's verdicts for measure 1 read "m1b1 1:0 right"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario Outline: a natural harmonic is judged by the pitch it sounds
    Given track 1 holds "m1: w 6:12 natural harmonic | m2: w 1:0 | m3: w 1:0 | m4: w 1:0"
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b1's note as <pitch>
    Then the verdict of m1b1 6:12 in take 1 of track 2 reads "<verdict>"

    Examples:
      | pitch | verdict                 |
      | E3    | right                   |
      | E2    | wrong pitch (played E2) |

  # Scoring again, undo, deleting, saving

  Scenario: scoring a take again replaces its result
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 70 ms late
    And I have set the scoring preset to Strict
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2 reads "score 99: pitch 100, timing 96, length 100; against track 1, Strict"

  Scenario: scoring a take is an undo step of its own, after the recording's
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I undo
    Then take 1 of track 2 has no score
    And track 2's takes read "take 1: m1b1 to m5b1"

  Scenario: redoing the score brings it back
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have undone
    When I redo
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: undoing the recording too takes its scores away with its takes
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have undone
    When I undo
    Then track 2 has no takes

  Scenario: a loop recording's scores are one undo step, however many takes it made
    Given I have set the Loop Range to measures 1 to 2 and turned on Play looped
    And I have recorded from measure 1 beat 1 for 2 passes while the player plays the notes of track 1
    When I undo
    Then take 1 of track 2 has no score
    And take 2 of track 2 has no score

  Scenario: a recording whose takes were not scored is one undo step
    Given I have turned off scoring my takes
    And I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I undo
    Then track 2 has no takes

  Scenario: undoing scoring a take again brings back the result it replaced
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 70 ms late
    And I have set the scoring preset to Strict
    And I have scored take 1 of track 2 against track 1
    When I undo
    Then take 1 of track 2 reads "score 100: pitch 100, timing 99, length 100; against track 1, Normal"

  Scenario: a refused score is no undo step
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have removed the notes of measure 1 of track 1
    When I score take 1 of track 2 against track 1
    Then the action is refused, saying "Track 1 has no notes where take 1 is."
    And the undo history is as it was before scoring

  Scenario: deleting a scored take deletes its score, and undoing brings both back
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have deleted take 1 of track 2
    When I undo
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a scored take's result opens again as it was
    Given the clock read 2026-11-23 10:15 when I recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 100 ms late and an A4 at m2b3 +100 ms for an eighth
    When I save the song and open it again
    Then take 1 of track 2 reads "score 96: pitch 100, timing 97, length 100; against track 1, Normal"
    And the verdict of m1b2 1:2 in take 1 of track 2 reads "late 100 ms"
    And take 1 of track 2's extra notes read "A4 at m2b3 +100 ms"
    And take 1 of track 2's tuning reads "in tune"
    And take 1 of track 2 was scored at 2026-11-23 10:15

  Scenario: a result whose tab has changed since says so, and hides the verdicts of the measures that changed
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I change track 1's note on m2b2 string 2 to fret 3
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal; the tab has changed in measure 2 since"
    And take 1 of track 2's verdicts for measure 2 read "changed since scoring"
    And take 1 of track 2's verdicts for measure 1 read "m1b1 1:0 right, m1b2 1:2 right, m1b3 1:3 right, m1b4 1:5 right"

  Scenario: a tab changed, then changed back by undo, has not changed since scoring
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have changed track 1's note on m2b2 string 2 to fret 3
    When I undo
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a tab changed in a measure the take does not cover has not changed since scoring
    Given I have recorded from measure 2 beat 1 to measure 4 beat 1 while the player plays the notes of track 1
    When I change track 1's note on m1b2 string 1 to fret 3
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: a result whose tab has changed says so after saving and opening again
    Given I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    And I have changed track 1's note on m2b2 string 2 to fret 3
    When I save the song and open it again
    Then take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal; the tab has changed in measure 2 since"
