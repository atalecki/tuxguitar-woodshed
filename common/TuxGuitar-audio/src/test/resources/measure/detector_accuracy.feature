Feature: Measuring the real note detector
  Not a specification: how well Basic Pitch hears Woodshed Guitar's dry voice playing tab with known notes, so the thresholds of
  the detector scenarios can be set from it. Run with mvn test -Dtest=MeasureDetector (after the detector module is
  built); each scenario adds a line to target/detector-accuracy.txt. A shift plays the take that many cents higher
  (lower when negative) by reading its samples at a rate that much higher.

  Scenario Outline: <label>
    Given a new song with one guitar track and 4 measures of 4/4 at <bpm> bpm
    And the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "<tab>"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    When the note detector hears take 1 of track 2 against track 1, shifted by <cents> cents
    Then how well it heard track 1 of take 1 of track 2 is written as "<label>"

    Examples: the part of the @detector scenarios, at the pitch played and shifted
      | label                       | bpm | cents | tab                                                                                                                            |
      | melody, in tune             | 120 | 0     | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m4: h 1:3, h 1:0 |
      | melody, 10 cents sharp      | 120 | 10    | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m4: h 1:3, h 1:0 |
      | melody, 20 cents flat       | 120 | -20   | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m4: h 1:3, h 1:0 |
      | melody, 17 cents sharp      | 120 | 17    | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m4: h 1:3, h 1:0 |
      | melody, 40 cents flat       | 120 | -40   | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m4: h 1:3, h 1:0 |

    Examples: chords
      | label                       | bpm | cents | tab                                                                                                      |
      | chords, whole notes         | 120 | 0     | m1: w 6:0 5:2 4:2 3:1 2:0 1:0 \| m2: w 6:3 5:2 4:0 3:0 2:0 1:3 \| m3: w 5:0 4:2 3:2 2:2 1:0 \| m4: w 4:0 3:2 2:3 1:2 |
      | power chords, quarters      | 120 | 0     | m1: q 6:0 5:2, q 6:3 5:5, q 6:5 5:7, q 6:3 5:5 \| m2: q 5:0 4:2, q 5:3 4:5, q 5:5 4:7, q 5:3 4:5                     |

    Examples: across the neck
      | label                       | bpm | cents | tab                                                                                                      |
      | low strings, quarters       | 120 | 0     | m1: q 6:0, q 6:1, q 6:3, q 6:5 \| m2: q 5:0, q 5:2, q 5:3, q 5:5 \| m3: q 4:0, q 4:2, q 4:3, q 4:5               |
      | high frets, quarters        | 120 | 0     | m1: q 1:12, q 1:14, q 1:15, q 1:17 \| m2: q 1:19, q 1:20, q 1:22, q 2:15 \| m3: q 3:14, q 3:16, q 2:17, q 1:15   |

    Examples: how short a note it still finds: sixteenths, then eighths, alternating two pitches
      | label                       | bpm | cents | tab                                                                                                                                                  |
      | sixteenths at 60 bpm, 250 ms  | 60  | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7                               |
      | sixteenths at 90 bpm, 167 ms  | 90  | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7                               |
      | sixteenths at 110 bpm, 136 ms | 110 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7                               |
      | sixteenths at 120 bpm, 125 ms | 120 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7                               |
      | sixteenths at 150 bpm, 100 ms | 150 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7                               |
      | eighths at 180 bpm, 167 ms    | 180 | 0     | m1: e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7 \| m2: e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7                       |
      | eighths at 240 bpm, 125 ms    | 240 | 0     | m1: e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7 \| m2: e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7, e 1:5, e 1:7                       |
      | sixteenths at 200 bpm, 75 ms | 200 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7 |
      | sixteenths at 240 bpm, 62.5 ms | 240 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7 |
      | sixteenths at 300 bpm, 50 ms | 300 | 0     | m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7 |
      | one pitch, eighths at 120 bpm, 250 ms | 120 | 0 | m1: e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5 \| m2: e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5, e 1:5 |
      | one pitch, sixteenths at 90 bpm, 167 ms | 90 | 0 | m1: s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5 |
      | one pitch, sixteenths at 120 bpm, 125 ms | 120 | 0 | m1: s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5 |
      | one pitch, sixteenths at 150 bpm, 100 ms | 150 | 0 | m1: s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5, s 1:5 |

  Scenario Outline: <label>
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And the note detector is installed from the pinned files
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And track 1 holds "<tab>"
    And I have recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1<played>
    When the note detector hears take 1 of track 2 against track 1, shifted by <cents> cents
    Then how well it heard track 1 of take 1 of track 2 is written as "<label>"

    Examples: sine tones (the player's), exactly at pitch, flat by the cents given, or shifted sharp
      | label                    | cents | played           | tab                                                                                                                            |
      | sines, in tune           | 0     |                  | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: q 3:0, q 3:2, q 4:2, q 4:0 \| m4: h 1:3, h 1:0 |
      | sines, 10 cents flat     | 0     | , 10 cents flat  | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: q 3:0, q 3:2, q 4:2, q 4:0 \| m4: h 1:3, h 1:0 |
      | sines, 20 cents flat     | 0     | , 20 cents flat  | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: q 3:0, q 3:2, q 4:2, q 4:0 \| m4: h 1:3, h 1:0 |
      | sines, 10 cents sharp    | 10    |                  | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: q 3:0, q 3:2, q 4:2, q 4:0 \| m4: h 1:3, h 1:0 |
      | sines, 20 cents sharp    | 20    |                  | m1: q 1:0, q 1:2, q 1:3, q 1:5 \| m2: q 2:0, q 2:1, q 2:3, q 1:0 \| m3: q 3:0, q 3:2, q 4:2, q 4:0 \| m4: h 1:3, h 1:0 |

  Scenario Outline: <label>
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "<tab>"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    Then the pitch of take 1 of track 2 is written as "<label>"

    Examples: Woodshed Guitar's own pitch (no detector)
      | label                     | tab        |
      | Woodshed A4 (1:5)         | m1: w 1:5  |
      | Woodshed E4 (1:0)         | m1: w 1:0  |
      | Woodshed A2 (5:0)         | m1: w 5:0  |
      | Woodshed G3 (3:0)         | m1: w 3:0  |
