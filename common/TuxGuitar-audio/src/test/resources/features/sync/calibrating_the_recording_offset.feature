@calibration
Feature: Calibrating the recording offset
  Some audio drivers report their latency wrong, so what I play in time lands early or late in my takes and costs me
  timing score. Calibration measures the error for me: TuxGuitar plays clicks, hears them come back on an input (over my
  guitar cable, or a microphone near the speakers), and compares the way they took with what the driver reports. The
  recording offset it finds belongs to the audio devices it was measured on, and is kept only when I use it.

  # At 44100 Hz a millisecond is 44.1 samples. Takes that land late need a positive offset, takes that land early a
  # negative one. A calibration first finds how loud its clicks must be, then plays 8 (the ones counted), opens the audio
  # device again and plays 8 more; each click is played once the one before was heard, or was not within a second. "A cable carries the output to input channel 1": what the
  # device sounds arrives there its real output and input latency later as loud as it was played unless said otherwise.

  Background:
    Given a new song with one guitar track and 4 measures of 4/4 at 120 bpm
    And I have set the MIDI Port to "TuxGuitar Synthesizer"
    And I have set the audio device to "Test Interface" with 900 samples of input latency and 0 of output latency

  # Slice 1: an offset per combination of audio devices

  Rule: each combination of host API, input and output has a recording offset of its own

    Background:
      Given the audio devices are:
        | host API | device    | inputs | outputs |
        | WASAPI   | Interface | 2      | 2       |
        | WASAPI   | Pedal     | 2      | 2       |
        | ASIO     | Interface | 2      | 2       |
      And the default input and output of "WASAPI" are "Interface"
      And I have chosen the input "Interface" and the output "Interface" of "WASAPI"
      And I have set the recording offset to 64 samples

    Scenario Outline: other audio devices do not take over the offset of those I set it for
      When I choose the input "<input>" and the output "<output>" of "<host API>"
      Then the recording offset is <offset> samples

      Examples:
        | host API | input     | output    | offset |
        | WASAPI   | Interface | Interface | 64     |
        | WASAPI   | Pedal     | Interface | 0      |
        | WASAPI   | Interface | Pedal     | 0      |
        | ASIO     | Interface | Interface | 0      |

    Scenario: going back to audio devices brings their offset back
      Given I have chosen the input "Pedal" and the output "Pedal" of "WASAPI"
      And I have set the recording offset to -20 samples
      When I choose the input "Interface" and the output "Interface" of "WASAPI"
      Then the recording offset is 64 samples
      And the recording offset of the input "Pedal" and the output "Pedal" of "WASAPI" is -20 samples

    Scenario: the default devices have the offset of the devices they are
      When I choose the default input and the default output of "WASAPI"
      Then the recording offset is 64 samples

    Scenario: the offsets are still there after TuxGuitar is started again
      Given I have chosen the input "Pedal" and the output "Pedal" of "WASAPI"
      And I have set the recording offset to -20 samples
      When I start TuxGuitar again
      Then the recording offset is -20 samples
      And the recording offset of the input "Interface" and the output "Interface" of "WASAPI" is 64 samples

    Scenario: the one offset of an older TuxGuitar goes to the audio devices chosen in it, and to no others
      Given an older TuxGuitar kept the input "Pedal" and the output "Pedal" of "WASAPI" and a recording offset of 100 samples
      When I start TuxGuitar again
      Then the recording offset is 100 samples
      And the recording offset of the input "Interface" and the output "Pedal" of "WASAPI" is 0 samples

  # Slice 2: measuring

  Rule: calibration finds what the driver reports wrong

    Scenario Outline: the offset is the real round trip less the reported one
      Given I have set the audio device to "Test Interface" with <real> samples of input latency, reporting <reported>
      And a cable carries the output to input channel 1
      When I calibrate the recording offset
      Then the calibration heard 16 of 16 clicks on input channel 1
      And the calibration found a recording offset of <offset> samples within 1 sample
      And the calibration says my takes were landing <landing>

      Examples:
        | real | reported | offset | landing      |
        | 1173 | 900      | 273    | 6.2 ms late  |
        | 900  | 1173     | -273   | 6.2 ms early |
        | 900  | 900      | 0      | in time      |

    Scenario: an offset already set is measured anew, not added to
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And I have set the recording offset to 100 samples
      And a cable carries the output to input channel 1
      When I calibrate the recording offset
      Then the calibration found a recording offset of 273 samples within 1 sample
      And the calibration says my takes were landing 3.9 ms late

    Scenario: once I use it, what I play in time lands on the beat
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And a cable carries the output to input channel 1
      And I have calibrated the recording offset and used what it found
      And I have added an audio track recording input channel 1
      And the player plays clicks of -0.25 on every beat on input channel 1
      And I have armed track 2
      When I record from measure 1 beat 1 to measure 3 beat 1
      Then take 1 of track 2 holds 8 clicks, each within 1 sample of a beat

    Scenario: the input the cable is in is found by itself
      Given a cable carries the output to input channel 2
      When I calibrate the recording offset
      Then the calibration heard 16 of 16 clicks on input channel 2

    Scenario Outline: how the clicks come back does not change what is found
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And <return>
      When I calibrate the recording offset
      Then the calibration found a recording offset of 273 samples within <tolerance> samples

      Examples:
        | return                                                                          | tolerance |
        | a cable carries the output to input channel 1, 20 dB quieter                    | 1         |
        | a cable carries the output to input channel 1, upside down                      | 1         |
        | a cable carries the output to input channel 1, with noise at -60 dBFS           | 5         |
        | a cable carries the output to input channel 1, its echo 6 dB quieter 5 ms later | 5         |

  Rule: the clicks are no louder than they have to be

    Scenario Outline: they start quiet and get louder only until they are heard
      Given a cable carries the output to input channel 1, <loss> dB quieter, with noise at -60 dBFS
      When I calibrate the recording offset
      Then the calibration heard 16 of 16 clicks on input channel 1
      And the loudest click it played was at <loudest> dBFS

      # from -40 dBFS in steps of 6 dB; heard once 12 dB above the noise

      Examples:
        | loss | loudest |
        | 0    | -40     |
        | 10   | -34     |
        | 30   | -16     |

    Scenario: they never get louder than -10 dBFS
      Given nothing carries the output to an input
      When I calibrate the recording offset
      Then the loudest click it played was at -10 dBFS

  Rule: only a measurement to trust can be used

    Scenario: clicks that do not come back find nothing, and I am told what to check
      Given nothing carries the output to an input
      When I calibrate the recording offset
      Then the calibration found nothing, because "no click was heard"
      And what it found cannot be used
      And the recording offset is 0 samples

    Scenario: a sound that is not the clicks is not taken for them
      Given nothing carries the output to an input
      And the player plays a 440 Hz tone on input channel 1
      When I calibrate the recording offset
      Then the calibration found nothing, because "no click was heard"

    # they agree when at least 6 of the 8 clicks after an opening took the same time, give or take 1 ms

    Scenario Outline: a few clicks spoilt by another sound do not spoil the measurement
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And a cable carries the output to input channel 1, <spoilt> of each 8 clicks arriving 20 ms late
      When I calibrate the recording offset
      Then the calibration <result>

      Examples:
        | spoilt | result                                                  |
        | 2      | found a recording offset of 273 samples within 1 sample |
        | 3      | found nothing, because "the clicks do not agree"        |

    Scenario Outline: a driver whose delay changes each time it is opened is told, and can still be used
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And a cable carries the output to input channel 1
      And the input latency is <more> samples longer when the audio device is opened again
      When I calibrate the recording offset
      Then the calibration found a recording offset of <offset> samples within 1 sample
      And the calibration <warning>
      And what it found can be used

      # more than 1 ms apart is a change; the offset is the middle of the two

      Examples:
        | more | offset | warning                                         |
        | 40   | 293    | says the delay is steady                        |
        | 441  | 494    | warns that the delay changed by 10.0 ms between openings |

    Scenario Outline: takes landing less than a millisecond off are told so
      Given I have set the audio device to "Test Interface" with <real> samples of input latency, reporting 900
      And a cable carries the output to input channel 1
      When I calibrate the recording offset
      Then the calibration says my takes were landing <off>

      Examples:
        | real | off           |
        | 940  | 0.9 ms late   |
        | 860  | 0.9 ms early  |

  Rule: nothing changes until I use what was found

    Background:
      Given I have set the audio device to "Test Interface" with 1173 samples of input latency, reporting 900
      And I have set the recording offset to 100 samples
      And a cable carries the output to input channel 1

    Scenario Outline: only using it keeps it
      Given I have calibrated the recording offset
      When I <do> what it found
      Then the recording offset is <offset> samples

      Examples:
        | do    | offset |
        | use   | 273    |
        | leave | 100    |

    Scenario: measuring again replaces what was found
      Given I have calibrated the recording offset
      And the cable now carries the output to input channel 1 another 100 samples later
      When I calibrate the recording offset again
      And I use what it found
      Then the recording offset is 373 samples

    Scenario: stopping a calibration under way keeps the offset
      When I stop a calibration after 3 clicks
      Then the recording offset is 100 samples
      And the audio device is open

    # a take scored again would be something new to undo

    Scenario: takes recorded before stay where they are, and so does their score
      Given I have added an audio track recording input channel 1
      And I have armed track 2
      And I have recorded from measure 1 beat 1 to measure 3 beat 1
      When I calibrate the recording offset and use what it found
      Then track 2's takes read "take 1: m1b1 to m3b1"
      And take 1 of track 2 is sample for sample what it was
      And there is nothing new to undo

  Rule: with nothing but my guitar on the input, I play along instead

    # an amplifier's USB input delivers the guitar only: no click can come back on it. 4 clicks give the tempo, 80 a
    # minute, and I hit muted strings on the next 16. The middle of how late I am is the offset. The first of
    # them must be heard: without it I may be a whole beat late

    Scenario Outline: the offset is how late my hits arrive over what the driver reports
      Given I have set the audio device to "Test Interface" with <real> samples of input latency, reporting 900
      And I hit the strings on each click on input channel 1
      When I calibrate the recording offset by playing along
      Then the calibration heard 16 of my 16 hits on input channel 1
      And the calibration found a recording offset of <offset> samples within 5 samples

      Examples:
        | real | offset |
        | 1173 | 273    |
        | 900  | 0      |
        | 700  | -200   |

    Scenario: how early or late I tend to play is part of it
      Given I hit the strings 20.0 ms after each click on input channel 1
      When I calibrate the recording offset by playing along
      Then the calibration found a recording offset of 882 samples within 5 samples
      And the calibration says my takes were landing 20.0 ms late

    Scenario: the input I play on is found by itself
      Given I hit the strings on each click on input channel 2
      When I calibrate the recording offset by playing along
      Then the calibration heard 16 of my 16 hits on input channel 2

    Scenario: it says how even my hits were
      Given I hit the strings up to 20.0 ms off each click on input channel 1
      When I calibrate the recording offset by playing along
      Then the calibration found a recording offset of 0 samples within 5 samples
      And the calibration says half of my hits were within 10.0 ms

    Scenario Outline: a few bad hits do not spoil it, many do
      Given I hit the strings on each click on input channel 1, but <bad>
      When I calibrate the recording offset by playing along
      Then the calibration <result>

      Examples:
        | bad                    | result                                                  |
        | miss 4 of them         | found a recording offset of 0 samples within 5 samples  |
        | miss 5 of them         | found nothing, because "too few hits were heard"        |
        | 6 of them 100 ms late  | found a recording offset of 0 samples within 5 samples  |
        | 7 of them 100 ms late  | found nothing, because "the hits are too uneven"        |

    Scenario: without a hit it finds nothing
      When I calibrate the recording offset by playing along
      Then the calibration found nothing, because "too few hits were heard"
      And what it found cannot be used
      And the recording offset is 0 samples

    # more than half a beat late, 375 ms, a hit is nearer to the next click than to its own, and would seem early: the
    # first one is missing then, and what seems more than 100 ms early is not taken for a player's hits either

    Scenario: hits that take too long to arrive are not taken for early ones
      Given I have set the audio device to "Test Interface" with 22950 samples of input latency, reporting 900
      And I hit the strings on each click on input channel 1
      When I calibrate the recording offset by playing along
      Then the calibration found nothing, because "the hits may be a beat late"
      And what it found cannot be used

    Scenario: the clicks play once through
      Given I hit the strings on each click on input channel 1
      When I calibrate the recording offset by playing along
      Then the audio device sounded 20 clicks

  Rule: a calibration has the audio device to itself

    Scenario: the clicks do not go round and round through a monitored track
      Given I have added an audio track recording input channel 1
      And I have armed track 2 and set its monitoring to Always
      And a cable carries the output to input channel 1
      When I calibrate the recording offset
      Then the audio device sounded each click once
      And track 2 is monitored again

    Scenario Outline: it does not start while the audio device is busy
      Given I have added an audio track recording input channel 1
      And I have armed track 2
      And <busy>
      When I try to calibrate the recording offset
      Then the calibration is refused, because "<reason>"
      And no click was played

      Examples:
        | busy                                      | reason               |
        | the song is playing                         | the song is playing  |
        | I am recording from measure 1 beat 1      | TuxGuitar is recording |
        | I am practising                           | a practice session is under way |

    Scenario Outline: it needs an output and an input
      Given <missing>
      When I try to calibrate the recording offset
      Then the calibration is refused, because "<reason>"

      Examples:
        | missing                                 | reason                      |
        | there is no audio device                | there is no audio device    |
        | the audio device opened without inputs  | the audio device has no input |

    Scenario: the song cannot be played or recorded until it is over
      Given a calibration is under way
      When I try to play the song
      Then the song does not play
      And the calibration goes on

  # Slice 3: the hint at Record

  Rule: Record says once that an audio device was never calibrated, and never insists

    # "The input question": which input to record from, asked at the first Record on an input device

    Scenario Outline: the input question offers calibration for audio devices without an offset of their own
      Given <before>
      When I record for the first time on the audio device
      Then the input question <offer>

      Examples:
        | before                                                   | offer                        |
        | the recording offset was never set                       | offers calibration           |
        | I have set the recording offset to 64 samples            | does not mention calibration |
        | I have calibrated and used a recording offset of 0 samples | does not mention calibration |

    # it also stands in the Recording window, for an audio device whose input question was answered before

    Scenario Outline: the Recording window says so for as long as it holds
      Given <before>
      Then the Recording window <offer>

      Examples:
        | before                                                     | offer                        |
        | the recording offset was never set                         | offers calibration           |
        | I have set the recording offset to 64 samples              | does not mention calibration |
        | I have calibrated and used a recording offset of 0 samples | does not mention calibration |
        | there is no audio device                                   | does not mention calibration |

    Scenario: I can record without calibrating
      Given the recording offset was never set
      And the input question offers calibration
      When I choose input channel 1
      Then TuxGuitar is recording from input channel 1

    Scenario: after calibrating, the input question still waits for my answer
      Given a cable carries the output to input channel 1
      And the input question offers calibration
      When I calibrate the recording offset and use what it found
      Then the input question no longer mentions calibration
      And TuxGuitar is not recording
