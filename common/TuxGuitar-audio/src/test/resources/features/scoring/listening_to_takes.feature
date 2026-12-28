Feature: Listening to takes
  I can list an audio track's takes and listen to any one of them: alone, or with the song's other tracks as backing.
  Listening plays that take where it was recorded, over the takes that would play there, from its first measure to its
  end; it changes nothing in the song. From the list I can also choose a take for its measures, delete it, and score it.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have armed track 2

  Scenario: the list shows each take, newest first, with its measures, length, when it was recorded and its score
    Given track 1 holds "m1: w 1:0 | m2: w 1:0 | m3: w 1:0 | m4: w 1:0"
    And the clock read 2026-11-23 10:15 when I recorded from measure 1 beat 1 to measure 3 beat 1
    And I have turned on scoring my takes
    And the clock read 2026-11-23 10:20 when I recorded from measure 1 beat 1 to the end of measure 4 while the player plays the notes of track 1
    When I list the takes of track 2
    Then the list reads "take 2: m1b1 to m5b1, 8.0 s, 2026-11-23 10:20, score 100; take 1: m1b1 to m3b1, 4.0 s, 2026-11-23 10:15, not scored"

  Scenario: a take keeps when it was recorded when the song is saved and opened again
    Given the clock read 2026-11-23 10:15 when I recorded from measure 1 beat 1 to measure 3 beat 1
    When I save the song and open it again
    Then the list of track 2's takes reads "take 1: m1b1 to m3b1, 4.0 s, 2026-11-23 10:15, not scored"

  Scenario: a take recorded before TuxGuitar kept the time shows none
    Given a song saved before takes kept when they were recorded, with one take on track 2
    When I list the takes of track 2
    Then the list reads "take 1: m1b1 to m3b1, 4.0 s, not scored"

  Scenario: listening to an older take alone plays it where newer takes would play, and nothing else
    Given track 2 has a take of a tone per measure of 220, 330, 440 Hz from measure 1 beat 1 to the end of measure 3
    And track 2 has a take of a 550 Hz tone from measure 1 beat 1 to the end of measure 3
    And track 1 holds "m1: w 1:0 | m2: w 1:0 | m3: w 1:0 | m4: w 1:0"
    When I listen to take 1 of track 2 alone
    Then the song plays from measure 1 beat 1 and stops at measure 4 beat 1
    And track 2 is heard sounding 220, 330 and 440 Hz in measures 1 to 3
    And track 1 is not heard

  Scenario: listening with the song plays the take with the other tracks
    Given track 2 has a take of a tone per measure of 220, 330, 440 Hz from measure 1 beat 1 to the end of measure 3
    And track 2 has a take of a 550 Hz tone from measure 1 beat 1 to the end of measure 3
    And track 1 holds "m1: w 1:0 | m2: w 1:0 | m3: w 1:0 | m4: w 1:0"
    When I listen to take 1 of track 2 with the song
    Then the song plays from measure 1 beat 1 and stops at measure 4 beat 1
    And track 2 is heard sounding 220, 330 and 440 Hz in measures 1 to 3
    And track 1 is heard in measures 1 to 3

  Scenario: listening starts at the take's first measure, wherever the caret is
    Given track 2 has a take of a 440 Hz tone from measure 2 beat 1 to the end of measure 3
    And the caret is on measure 4
    When I listen to take 1 of track 2 alone
    Then the song plays from measure 2 beat 1 and stops at measure 4 beat 1

  Scenario: a muted audio track still sounds the take I listen to
    Given track 2 has a take of a 440 Hz tone from measure 1 beat 1 to the end of measure 2
    And I have muted track 2
    When I listen to take 1 of track 2 alone
    Then track 2 is heard sounding 440 and 440 Hz in measures 1 to 2

  Scenario: stopping ends listening, and the song then plays its takes as before
    Given track 2 has a take of a 220 Hz tone from measure 1 beat 1 to the end of measure 2
    And track 2 has a take of a 550 Hz tone from measure 1 beat 1 to the end of measure 2
    And I have listened to take 1 of track 2 alone and stopped at measure 2 beat 1
    When I play the song from measure 1 beat 1
    Then track 2 is heard sounding 550 and 550 Hz in measures 1 to 2

  Scenario: listening to the take's end ends listening too
    Given track 2 has a take of a 220 Hz tone from measure 1 beat 1 to the end of measure 2
    And track 2 has a take of a 550 Hz tone from measure 1 beat 1 to the end of measure 2
    And I have muted track 2
    And I have listened to take 1 of track 2 alone
    When I play the song from measure 1 beat 1
    Then track 2 is not heard

  Scenario: listening changes nothing in the song
    Given track 2 has a take of a 440 Hz tone from measure 1 beat 1 to the end of measure 2
    And I have saved the song as a TuxGuitar file
    When I listen to take 1 of track 2 alone
    Then the song is not modified
    And the undo history is as it was before listening

  Scenario: listening is refused while recording
    Given track 2 has a take of a 440 Hz tone from measure 1 beat 1 to the end of measure 2
    And I am recording from measure 1 beat 1
    When I listen to take 1 of track 2 alone
    Then the action is refused

  Scenario: using a take from the list chooses it for the measures it covers
    Given track 2 has a take of a 220 Hz tone from measure 1 beat 1 to the end of measure 2
    And track 2 has a take of a 550 Hz tone from measure 1 beat 1 to the end of measure 4
    When I use take 1 of track 2
    Then track 2's playback reads "m1: take 1, m2: take 1, m3: take 2, m4: take 2"

  Scenario: deleting a take from the list can be undone
    Given track 2 has a take of a 220 Hz tone from measure 1 beat 1 to the end of measure 2
    And I have deleted take 1 of track 2 from the list
    When I undo
    Then track 2's takes read "take 1: m1b1 to m3b1"

  # Live: the app's player plays the take's measures on the live audio device, as the app listens (headless, the Test
  # Interface's backend); track 1 sounds Test Sine, MIDI note 35 plus the measure's number on every beat

  Scenario: listening live with the song plays the take's measures, the other tracks with it
    Given the VST3 folders hold the test plugins
    And I have chosen the VST3 instrument "Test Sine" for track 1
    And track 1 has a note on every beat, MIDI note 35 plus the measure's number
    And track 2 has a take of a 440 Hz tone from measure 2 beat 1 to the end of measure 3
    When I listen live to take 1 of track 2 with the song
    Then live, track 1 sounds measure 2's note on every beat from Play, then measure 3's

  Scenario: listening live alone silences the other tracks
    Given the VST3 folders hold the test plugins
    And I have chosen the VST3 instrument "Test Sine" for track 1
    And track 1 has a note on every beat, MIDI note 35 plus the measure's number
    And track 2 has a take of a 440 Hz tone from measure 2 beat 1 to the end of measure 3
    When I listen live to take 1 of track 2 alone
    Then live, track 1 is not heard
