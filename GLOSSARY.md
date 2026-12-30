# TuxGuitar

A tablature editor and player that can also record a player's performance and score it against the tab.

## Language

### Recording and scoring

**Recording**:
The act of capturing the player's performance, from Record to Stop.
_Avoid_: Using "recording" for what is kept afterwards; that is a **Take**

**Take**:
What one **Recording**, or one loop pass of it, leaves in the song.
_Avoid_: Recording, clip, audio file

**Armed track**:
An audio track that the next **Recording** or **Recorded session** goes into.
_Avoid_: Record-enabled track, active track

**Recorded session**:
A practice session whose every pass is recorded and scored, because the player chose so before starting it.
_Avoid_: Armed session, scored practice

**Score**:
How closely a **Take** matches the tab, from 0 to 100.
_Avoid_: Using "score" alone for the written music; say tab or notation

### Audio devices

**Stand-in device**:
A default audio device TuxGuitar opens because the one the player chose was not found; no **Recording** is made from it.
_Avoid_: Fallback device, default device (that is one nobody had to choose)

### Latency

**Round trip**:
How long after TuxGuitar plays a sound the player's answer to it arrives; a **Take** is placed earlier by it.
_Avoid_: Using "latency" alone for the whole way; latency is what one part of it delays

**Recording offset**:
The correction to the **Round trip** for one combination of audio devices, made up of what their driver reports wrong.
_Avoid_: Latency setting, delay, compensation

**Calibration**:
Measuring the **Recording offset** by playing clicks and timing what comes back on the input: their **Echo**, or in a **Play-along** the player.
_Avoid_: Latency test, sync, tuning

**Way of calibrating**:
How a **Calibration** hears its clicks answered: by their **Echo** or in a **Play-along**.
_Avoid_: Mode, method

**Echo**:
The clicks of a **Calibration** heard back on an input, over a cable or a microphone.
_Avoid_: Feedback

**Play-along**:
A **Calibration** in which the player hits the strings on each click, for an input that nothing but the guitar reaches.
_Avoid_: Manual calibration, tap test
