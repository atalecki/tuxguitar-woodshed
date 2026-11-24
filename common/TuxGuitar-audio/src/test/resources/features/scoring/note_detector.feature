Feature: The note detector
  TuxGuitar hears the notes of a take with the note detector: Spotify's Basic Pitch model, run by ONNX Runtime. It is
  not part of TuxGuitar's download: the first time I turn on scoring my takes, or score a take without it, TuxGuitar
  offers to download it, saying how large it is, and downloads nothing until I agree. It checks what it downloaded
  against the checksums TuxGuitar pins, keeps it in TuxGuitar's folder on this computer, and checks it again each time
  it loads it. Until it is installed, scoring stays off. The offer names the licences of Basic Pitch and ONNX Runtime.
  Neither the download nor the detector sends anything about me or my songs: TuxGuitar turns ONNX Runtime's telemetry
  off.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And the detector download site is the test site

  # Installing it

  Scenario: turning on scoring without the detector offers to download it, saying how large it is
    Given the note detector is not installed
    When I turn on scoring my takes
    Then TuxGuitar offers to download the note detector, saying "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?"
    And scoring my takes is off until I answer
    And the test site was asked for nothing until I answered

  Scenario: accepting the download installs the detector and turns scoring on
    Given the note detector is not installed
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then the note detector is installed
    And scoring my takes is on

  Scenario: declining the download leaves scoring off, and downloads and keeps nothing
    Given the note detector is not installed
    And I will decline the download of the note detector
    When I turn on scoring my takes
    Then the note detector is not installed
    And scoring my takes is off
    And the test site was asked for nothing
    And the note detector's folder holds nothing

  Scenario: with the detector installed, turning on scoring asks nothing and downloads nothing
    Given the note detector has been installed
    When I turn on scoring my takes
    Then TuxGuitar did not offer to download the note detector
    And scoring my takes is on
    And the test site was asked for nothing

  Scenario Outline: a download that fails leaves scoring off, saying why, and installs nothing
    Given the note detector is not installed
    And the test site <fault>
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then I am told "<reason>"
    And the note detector is not installed
    And the note detector's folder holds nothing
    And scoring my takes is off

    Examples:
      | fault                                  | reason                                                                         |
      | serves the model with one byte changed | The note detector could not be installed: the download is damaged.             |
      | serves the runtime cut short           | The note detector could not be installed: the download is damaged.             |
      | cannot be reached                      | The note detector could not be installed: the download site cannot be reached. |

  Scenario: after a download that failed, turning on scoring again installs the detector
    Given the note detector is not installed
    And the test site serves the model with one byte changed
    And I have turned on scoring my takes, accepting the download, and been told "The note detector could not be installed: the download is damaged."
    And the test site serves the pinned files as they are
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then the note detector is installed
    And scoring my takes is on

  Scenario: the download asks for nothing but the pinned files, and says nothing about me
    Given the song is named "Midnight Practice"
    And the note detector is not installed
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then the test site was asked only for the pinned ONNX Runtime and Basic Pitch files
    And no request carried my user name, my song or a cookie

  Scenario: an installed detector whose files were damaged offers to download it again
    Given the note detector has been installed
    And one byte of its model file has changed
    When I turn on scoring my takes
    Then TuxGuitar offers to download the note detector, saying "The note detector is damaged. Download it again (48.8 MB)?"

  Scenario: on a computer ONNX Runtime does not run on, turning on scoring is refused and nothing is downloaded
    Given this computer is a Mac with an Intel processor
    And the note detector is not installed
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then I am told "The note detector is not available on this computer."
    And TuxGuitar did not offer to download the note detector
    And the test site was asked for nothing
    And scoring my takes is off

  # While it downloads

  Scenario: the download says how far it has got, in MB of the whole
    Given the note detector is not installed
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then the download said how far it had got, from "0.0 of 48.8 MB" to "48.8 of 48.8 MB", never going back
    And scoring my takes is on

  Scenario: cancelling the download installs nothing, leaves scoring off and says so
    Given the note detector is not installed
    And I will accept the download of the note detector and cancel it halfway
    When I turn on scoring my takes
    Then I am told "The download of the note detector was cancelled."
    And the note detector is not installed
    And the note detector's folder holds nothing
    And scoring my takes is off

  Scenario: a note detector TuxGuitar has loaded is downloaded again only after TuxGuitar restarts
    Given the note detector has been installed
    And TuxGuitar has loaded the note detector's files
    And one byte of its model file has changed
    And I will accept the download of the note detector
    When I turn on scoring my takes
    Then I am told "The note detector is in use until TuxGuitar restarts. Restart TuxGuitar, then turn on scoring my takes again to download it again."
    And the test site was asked for nothing
    And scoring my takes is off

  # When TuxGuitar starts

  Scenario: scoring my takes remembered on starts on, quietly, when the note detector is installed
    Given the note detector has been installed
    And TuxGuitar's settings remember scoring my takes on, Strict
    When TuxGuitar starts
    Then scoring my takes is on
    And the scoring preset is Strict
    And TuxGuitar did not offer to download the note detector

  Scenario: scoring my takes remembered on starts off, offering nothing, when the note detector is not installed
    Given the note detector is not installed
    And TuxGuitar's settings remember scoring my takes on, Strict
    When TuxGuitar starts
    Then scoring my takes is off
    And the scoring preset is Strict
    And TuxGuitar did not offer to download the note detector
    And the test site was asked for nothing

  Scenario: TuxGuitar's settings without scoring start with scoring off and Normal
    Given the note detector has been installed
    And TuxGuitar's settings hold nothing about scoring
    When TuxGuitar starts
    Then scoring my takes is off
    And the scoring preset is Normal

  Scenario: turning scoring on or off and choosing a preset are remembered in TuxGuitar's settings
    Given the note detector has been installed
    And I have set the scoring preset to Relaxed
    When I turn on scoring my takes
    Then TuxGuitar's settings now remember scoring my takes on, Relaxed
    When I turn off scoring my takes
    Then TuxGuitar's settings now remember scoring my takes off, Relaxed

  Scenario: turning scoring on that is refused is remembered off
    Given the note detector is not installed
    And I will decline the download of the note detector
    When I turn on scoring my takes
    Then TuxGuitar's settings now remember scoring my takes off, Normal

  # Scoring a take with it

  Scenario: scoring a take without the detector offers to download it; declining refuses, saying why
    Given I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have recorded from measure 1 beat 1 to measure 2 beat 1
    And the note detector is not installed
    And I will decline the download of the note detector
    When I score take 1 of track 2 against track 1
    Then TuxGuitar offers to download the note detector, saying "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?"
    And the scoring progress reads "Not scored: There is no note detector to hear the take with."
    And the test site was asked for nothing

  Scenario: a detector damaged after it was installed is found when it is loaded to score a take
    Given I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have recorded from measure 1 beat 1 to measure 2 beat 1
    And the note detector has been installed
    And I have turned on scoring my takes
    And one byte of its model file has changed
    And I will decline the download of the note detector
    When I score take 1 of track 2 against track 1
    Then TuxGuitar offers to download the note detector, saying "The note detector is damaged. Download it again (48.8 MB)?"
    And the scoring progress reads "Not scored: There is no note detector to hear the take with."

  # Hearing real notes: Basic Pitch on a plucked string, installed from the pinned files (see the README, @detector).
  # Thresholds are measured on Woodshed Guitar's dry voice (README, "How well the note detector hears"), to be
  # confirmed: it hears every note of these parts at its pitch and on time; of the notes it hears that were not played,
  # overtones are not extra notes, nor are ghosts an octave below a low string (E1 under the open E2).

  @detector
  Scenario: once installed, the real detector scores a take recorded through the Test Interface
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays track 1 on Woodshed Guitar's dry voice
    Then take 1 of track 2's score is at least 95
    And take 1 of track 2's pitch score is at least 95
    And take 1 of track 2's timing score is at least 95
    And take 1 of track 2 has no extra notes

  @detector
  Scenario: a part played as written by Woodshed Guitar scores at least 95 with no extra notes, every note at its pitch and on time
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2's score is at least 95
    And take 1 of track 2's pitch score is at least 95
    And take 1 of track 2's timing score is at least 95
    And take 1 of track 2 has no extra notes

  @detector
  Scenario: three wrong notes played by Woodshed Guitar are the three wrong pitches
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4, with m1b2's note at fret 1, m2b3's at fret 5 and m4b1's at fret 1
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2's wrong pitches read "m1b2 1:2 (played F4), m2b3 2:3 (played E4), m4b1 1:3 (played F4)"

  @detector
  Scenario: a chord played by Woodshed Guitar is heard note by note
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "m1: w 6:0 5:2 4:2 3:1 2:0 1:0 | m2: w 6:3 5:2 4:0 3:0 2:0 1:3 | m3: w 5:0 4:2 3:2 2:2 1:0 | m4: w 4:0 3:2 2:3 1:2"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2's pitch score is at least 90

  @detector
  Scenario: a run of sixteenths at 120 bpm (125 ms each) on two frets is heard note by note
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "m1: s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7, s 1:5, s 1:7"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2's pitch score is at least 95
    And take 1 of track 2's timing score is at least 95

  # The real detector's contour is a third of a semitone a step; TuxGuitar reads each single note's pitch finely from
  # the take (README, Fine pitch)
  @detector
  Scenario: a part played in tune by Woodshed Guitar reads in tune
    Given the note detector is installed from the pinned files
    And the VST3 folders hold the test plugins and TuxGuitar's own plugins
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And I have added an audio track recording input channel 1
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: w 6:0 5:2 4:2 3:1 2:0 1:0 | m4: h 1:3, h 1:0"
    And track 2 has a take of track 1 played by Woodshed Guitar's dry voice from measure 1 beat 1 to the end of measure 4
    When I score take 1 of track 2 against track 1
    Then take 1 of track 2's tuning reads "in tune"

  @detector
  Scenario: a take played 20 cents flat reads about 20 cents flat
    Given the note detector is installed from the pinned files
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: q 3:0, q 3:2, q 4:2, q 4:0 | m4: h 1:3, h 1:0"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1, 20 cents flat
    Then take 1 of track 2's pitch score is at least 95
    And take 1 of track 2's tuning reads "about 20 cents flat"

  @detector
  Scenario Outline: one note 40 cents sharp is read 40 cents sharp
    Given the note detector is installed from the pinned files
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: q 3:0, q 3:2, q 4:2, q 4:0 | m4: h 1:3, h 1:0"
    And I have added an audio track recording input channel 1
    And I have armed track 2
    And I have turned on scoring my takes
    And I have set the scoring preset to <preset>
    When I record from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1 with m1b2's note 40 cents sharp
    Then the verdict of m1b2 1:2 in take 1 of track 2 reads "<verdict>"
    And take 1 of track 2's tuning reads "in tune"

    Examples:
      | preset | verdict                            |
      | Normal | right                              |
      | Strict | wrong pitch (played F#4 +40 cents) |
