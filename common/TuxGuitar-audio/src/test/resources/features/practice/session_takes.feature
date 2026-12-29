@practice-workflow @session-takes
Feature: Recording and scoring takes during practice sessions
  When I practise, I want every turn I play heard and scored, so that the practice history knows how each section went,
  and the song to keep my best take of each section without my recording it apart. An interleaved practice or click-up
  session records only with "Record and score this session" on; with it off it is a session as before, whatever is
  armed. Start sets up what recording needs: it offers to download the note detector, and arms the song's audio track,
  or adds one, when none is armed. Each pass it plays is a take of its own, scored against the tab track I choose once at
  Start, and its score goes into the practice history. The takes stay with the session while it plays, not in the
  song, so practising makes no undo step; when the session ends, the song keeps the best-scoring take of each section,
  as one undo step, and the other takes are dropped. The takes it keeps do not change what the song plays: I choose one
  myself (Use this take) to hear it.

  # A measure of 4/4 at 120 bpm lasts 2 seconds (88200 samples); a session's turns have their Count In (2 seconds)
  # before them, which no take holds. "Pass by pass": what the player plays on the first pass, the second ..., the last
  # one named on every pass after it.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And track 1 holds "m1: q 1:0, q 1:2, q 1:3, q 1:5 | m2: q 2:0, q 2:1, q 2:3, q 1:0 | m3: h 1:3, h 1:0 | m4: h 1:3, h 1:0"
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface"
    And the note detector is the Test Detector
    And I have added an audio track recording input channel 1
    And I have turned on "Record and score this session"

  # Recording only with "Record and score this session" on. Record leaves its track armed: that alone records no session

  Scenario: with "Record and score this session" off, a session records nothing and scores nothing, a track armed or not
    Given I have turned off "Record and score this session"
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    And I have set interleaved practice's plays per turn to 2
    When I practise 1 turn while the player plays the notes of track 1
    Then track 2 has no takes
    And the practice history's scores read ""
    And the undo history is as it was before practising

  Scenario Outline: each pass is scored into the practice history (<session>)
    Given I have armed track 2
    And <set>
    When <practise> while the player plays pass by pass: the notes of track 1; the notes of track 1 without m1b1's note; the notes of track 1
    Then the practice history's scores read "<scores>"

    Examples:
      | session                 | set                                                                                     | practise                         | scores          |
      | three plays of one turn | I have set interleaved practice to measures over measures 1 to 1 with 3 plays per turn | I practise 1 turn                | m1: 100, 75, 100 |
      | a click-up's two steps  | I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50% | I practise interleaved click-up | m1: 75, 100      |

  Scenario: a pass's score remembers the tempo it was played at and the tab track it was scored against
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    When I practise interleaved click-up while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then the practice history's last score of measure 1 reads "100 at 100%, against track 1, Normal"

  # recorded means scored: a session does not record what it cannot score
  Scenario: a session that records scores its passes with scoring my takes off
    Given I have armed track 2
    And I have turned off scoring my takes
    And I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn while the player plays the notes of track 1
    Then the practice history's scores read "m1: 100"

  # The best take of each section, kept when the session ends

  Scenario: when the session ends, the song keeps the best-scoring take of the section, with its score
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 3 plays per turn
    When I practise 1 turn while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1; the notes of track 1 without m1b1's and m1b2's notes
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 1 of track 2 is 88200 samples long

  # a section is what one turn plays: the same measure (or block) chosen in another turn is the same section
  Scenario: each section keeps its own best take, numbered in the order they were recorded
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 4 turns while the player plays pass by pass: the notes of track 1 without m1b1's and m2b1's notes; the notes of track 1
    Then track 2's takes read "take 2: m2b1 to m3b1, take 1: m1b1 to m2b1"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And take 2 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"

  Scenario: each armed track keeps its own best take of each section
    Given I have added an audio track recording input channel 1
    And I have armed track 2
    And I have armed track 3
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    When I practise 1 turn while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And track 3's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 3 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And the practice history's scores read "m1: 100, 100, 75, 75"

  # a pass is scored against the tab track's notes where it is: a section without any is neither scored nor kept
  Scenario: a pass with no notes to score against is neither scored nor kept
    Given I have removed the notes of measure 2 of track 1
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns while the player plays the notes of track 1
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And the practice history's scores read "m1: 100"

  Scenario: of two takes that score the same, the earlier is kept
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    When I practise 1 turn while the player plays pass by pass: the notes of track 1, 30 cents flat; the notes of track 1
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 2's tuning reads "about 30 cents flat"

  Scenario: a click-up keeps the best of a section's steps, whatever tempo each played at
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    When I practise interleaved click-up while the player plays pass by pass: the notes of track 1; the notes of track 1 without m1b1's note
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 2 is 176400 samples long

  Scenario: a pass cut short by Stop is neither scored nor kept
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 3 plays per turn
    When I practise 1 turn and stop at pass 3's first measure beat 3 while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1 without m1b2's note; the notes of track 1
    Then the practice history's scores read "m1: 75, 75"
    And track 2's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 2's verdicts read "m1b1 1:0 missed, m1b2 1:2 right, m1b3 1:3 right, m1b4 1:5 right"

  # the takes kept play only where I choose them: each measure plays the take it played before the session, or none
  Scenario: the takes a session keeps do not change what the song plays
    Given I have armed track 2
    And I have recorded from measure 2 beat 1 to the end of measure 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns while the player plays the notes of track 1
    Then track 2's takes read "take 3: m1b1 to m2b1, take 2: m2b1 to m3b1, take 1: m2b1 to m3b1"
    And track 2's playback reads "m1: none, m2: take 1, m3: none, m4: none"

  Scenario: the take I had chosen for a measure still plays there after a session
    Given I have armed track 2
    And I have recorded from measure 1 beat 1 to the end of measure 1
    And I have recorded from measure 1 beat 1 to the end of measure 1
    And I have chosen take 1 of track 2 for measures 1 to 1
    And I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn while the player plays the notes of track 1
    Then track 2's takes read "take 3: m1b1 to m2b1, take 2: m1b1 to m2b1, take 1: m1b1 to m2b1"
    And track 2's playback reads "m1: take 1, m2: none, m3: none, m4: none"

  Scenario: using a kept take plays it
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    And I have practised 1 turn while the player plays the notes of track 1
    When I use take 1 of track 2
    Then track 2's playback reads "m1: take 1, m2: none, m3: none, m4: none"

  # One undo step at the end

  Scenario: keeping the best takes is one undo step
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns while the player plays the notes of track 1
    Then the undo history holds 1 step more than before practising

  Scenario: undoing it takes the kept takes out of the song, and leaves the turns' scores in the practice history
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    And I have practised 1 turn while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    When I undo
    Then track 2 has no takes
    And the practice history's scores read "m1: 100, 75"

  Scenario: redoing it keeps the takes and their scores again
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    And I have practised 1 turn while the player plays the notes of track 1
    And I have undone
    When I redo
    Then track 2's takes read "take 1: m1b1 to m2b1"
    And take 1 of track 2 reads "score 100: pitch 100, timing 100, length 100; against track 1, Normal"
    And the practice history's scores read "m1: 100"

  Scenario: a session that keeps takes marks the song modified
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    And I have saved the song as a TuxGuitar file
    When I practise 1 turn while the player plays the notes of track 1
    Then the song is modified, its practice id aside

  # Practice counted once

  Scenario: the measures a recording session plays count as practised once
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    When I practise 1 turn while the player plays the notes of track 1
    Then the practice history's practice reads "m1: 4.0 s at 100%"

  # The tab track, asked once at Start

  Scenario: with several tab tracks, TuxGuitar asks once at Start which to score against, offering the tab tracks only
    Given I have added a guitar track named "Lead"
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    When I practise 1 turn while the player plays the notes of track 1
    Then TuxGuitar asked once which track to score against, offering "track 1: Track 1, track 3: Lead", track 1 chosen first
    And the practice history's scores read "m1: 100, 100"

  Scenario: with one tab track, TuxGuitar does not ask
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn while the player plays the notes of track 1
    Then TuxGuitar did not ask which track to score against

  Scenario: declining the question starts nothing
    Given I have added a guitar track named "Lead"
    And I have armed track 2
    And I will decline the question which track to score against
    And I have set interleaved practice to measures over measures 1 to 1
    When I try to practise 1 turn while the player plays the notes of track 1
    Then the practice history's practice reads ""
    And track 2 has no takes

  # Refused at Start: a session does not record what it cannot score

  Scenario Outline: when the note detector is not installed, Start offers to download it, and declining starts nothing (<mode>)
    Given no note detector is installed
    And I will decline the download of the note detector
    And I have armed track 2
    And <set>
    When I try to <practise>
    Then TuxGuitar offers to download the note detector, saying "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?"
    And the test site was asked for nothing
    And the practice history's practice reads ""

    Examples:
      | mode                  | set                                                                                       | practise                       |
      | Interleaved practice  | I have set interleaved practice to measures over measures 1 to 1                         | practise 1 turn                |
      | Interleaved click-up  | I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50% | practise interleaved click-up  |

  Scenario: a session that records is refused on a computer the note detector does not run on
    Given no note detector is installed
    And this computer is a Mac with an Intel processor
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    When I try to practise 1 turn
    Then starting is refused, saying "Interleaved practice cannot record and score this session: the note detector is not available on this computer. Turn off Record and score this session to practise."

  Scenario: with "Record and score this session" off, a session needs no note detector
    Given I have turned off "Record and score this session"
    And no note detector is installed
    And I have set interleaved practice to measures over measures 1 to 1
    When I practise 1 turn
    Then the practice history's practice reads "m1: 2.0 s at 100%"

  Scenario: the refusal is said as the language TuxGuitar shows says it
    Given TuxGuitar's language says "{0} nimmt auf, aber die Notenerkennung fehlt." for the message "audio.session.refusal.detector-unsupported"
    And TuxGuitar's language says "Verschachteltes Üben" for the message "transport.practice.mode"
    And no note detector is installed
    And this computer is a Mac with an Intel processor
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1
    When I try to practise 1 turn
    Then starting is refused, saying "Verschachteltes Üben nimmt auf, aber die Notenerkennung fehlt."

  # Live: the session's takes follow its passes as they play, scored while the next turn plays

  Scenario: live, each pass is a take of its own from its first measure, the Count In in none
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns live while the player plays the notes of track 1
    Then track 2's takes read "take 2: m1b1 to m2b1, take 1: m2b1 to m3b1"
    And take 1 of track 2 is 88200 samples long
    And the practice history's scores read "m1: 100 | m2: 100"

  Scenario: live, a session's own recording does not end it and makes no undo step until it ends
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 4 turns live while the player plays the notes of track 1
    Then the practice history's scores read "m1: 100, 100 | m2: 100, 100"
    And the undo history holds 1 step more than before practising

  Scenario: live, Pause drops the paused pass's take, and the pass played again records again
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 2 plays per turn
    When I practise 1 turn live, pausing during pass 2 and playing again, while the player plays the notes of track 1
    Then the practice history's scores read "m1: 100, 100"

  Scenario: live, Stop during a pass keeps the passes before it, and that pass is neither scored nor kept
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 1 with 3 plays per turn
    When I practise 1 turn live and stop during pass 3 while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then the practice history's scores read "m1: 100, 75"
    And track 2's takes read "take 1: m1b1 to m2b1"

  # Repeat step and Previous step start the step again at once: the step's pass under way is neither scored nor kept
  Scenario: live, Repeat step drops the click-up step's pass under way, and the step played again records again
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    When I practise interleaved click-up live, choosing Repeat step during step 2's first measure, while the player plays the notes of track 1
    Then the practice history's scores read "m1: 100, 100"

  Scenario: live, a timed session records each pass, never a break
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    And I have turned interleaved practice's "Count In before each turn" off
    And I have turned the interval clock on, with turns of 1 minute, breaks of 10 seconds and sessions of 2 minutes
    When I practise the session live while the player plays the notes of track 1
    Then the practice history holds 60 scores, each 100

  Scenario: live, Record pressed during a session while the session records is still refused, and the session goes on recording
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 3 turns live, choosing Record during turn 2, while the player plays the notes of track 1
    Then Record is refused with no error message, the status line saying "Interleaved practice is under way: stop it to record."
    And the practice history's scores read "m1: 100 | m2: 100, 100"

  # Live: what TuxGuitar shows of the scores during the session, and the summary at its end

  Scenario: live, the turn TuxGuitar reports names the last scored turn and its score
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    And takes are scored in the background
    When I practise 3 turns live, scoring finishing after each turn, while the player plays pass by pass: the notes of track 1 without m2b1's note; the notes of track 1
    Then TuxGuitar reported during turn 2 "Turn 2 of 3: Measure 1 · last: Measure 2 75"
    And TuxGuitar reported during turn 3 "Turn 3 of 3: Measure 2 · last: Measure 1 100"

  Scenario: live, a click-up step TuxGuitar reports names the last scored section as click-up names its own
    Given I have armed track 2
    And I have set interleaved click-up to measures over measures 1 to 1, from 50% to 100% by 50%
    And takes are scored in the background
    When I practise interleaved click-up live, scoring finishing after each step, while the player plays pass by pass: the notes of track 1 without m1b1's note; the notes of track 1
    Then TuxGuitar reported during step 2 "Step 2 of 2: measure 1 at 100% · last: measure 1 75"

  Scenario: live, in a break the rest shows the last score
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    And I have turned the interval clock on, with turns of 1 minute, breaks of 10 seconds and sessions of 2 minutes
    When I practise the session live while the player plays the notes of track 1 without m2b1's note
    Then during the break before turn 2 the rest reads "Rest, 0:10, Next: Measure 1, Last: 75"

  Scenario: live, the takes are kept once the last pass is scored, and Score Results opens on the session's summary
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    And takes are scored in the background
    And I have practised 4 turns live while the player plays pass by pass: the notes of track 1 without m2b1's note; the notes of track 1
    And track 2 has no takes
    When scoring finishes
    Then track 2's takes read "take 2: m2b1 to m3b1, take 1: m1b1 to m2b1"
    And the session's summary reads "Measure 2: 2 passes, average 88, best 100 | Measure 1: 2 passes, average 100, best 100"

  Scenario: live, the tab track is asked once at Start, and declining starts nothing
    Given I have added a guitar track named "Lead"
    And I have armed track 2
    And I will decline the question which track to score against
    And I have set interleaved practice to measures over measures 1 to 2
    When I try to practise 2 turns live
    Then TuxGuitar asked once which track to score against, offering "track 1: Track 1, track 3: Lead", track 1 chosen first
    And interleaved practice has not started

  Scenario: live, when the note detector is not installed, Start offers to download it, and declining starts nothing
    Given no note detector is installed
    And I will decline the download of the note detector
    And I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I try to practise 2 turns live
    Then TuxGuitar offers to download the note detector, saying "The note detector (Spotify's Basic Pitch, Apache License 2.0, on Microsoft's ONNX Runtime, MIT License) is not installed. Download it now (48.8 MB)?"
    And interleaved practice has not started

  Scenario: live, with no track armed, Start arms the song's audio track and the session records on it
    Given I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns live while the player plays the notes of track 1
    Then track 2 is armed
    And track 2's takes read "take 2: m1b1 to m2b1, take 1: m2b1 to m3b1"
    And the practice history's scores read "m1: 100 | m2: 100"

  Scenario: live, in a song without an audio track, Start adds one and the session records on it
    Given I have removed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I practise 2 turns live while the player plays the notes of track 1
    Then track 2 is armed
    And track 2's takes read "take 2: m1b1 to m2b1, take 1: m2b1 to m3b1"
    And the practice history's scores read "m1: 100 | m2: 100"

  # a session that records does not play without recording: with no audio device open (the native library did not load,
  # or the devices did not open) it is refused at Start
  Scenario: a session that records is refused at Start when no audio device is open to record from
    Given I have armed track 2
    And I have set interleaved practice to measures over measures 1 to 2
    When I try to practise 2 turns with no audio device open
    Then starting is refused, saying "Interleaved practice cannot record this session: there is no audio device to record from. Choose one in Tools > Audio Device, or turn off Record and score this session."
    And interleaved practice has not started
