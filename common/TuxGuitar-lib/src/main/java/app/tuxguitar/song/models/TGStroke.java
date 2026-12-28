package app.tuxguitar.song.models;

import app.tuxguitar.song.factory.TGFactory;

public abstract class TGStroke {

	public static final int STROKE_NONE = 0;
	public static final int STROKE_UP = 1;
	public static final int STROKE_DOWN = -1;

	private int direction;
	private int value;

	public TGStroke(){
		this.direction = STROKE_NONE;
	}

	public int getDirection() {
		return this.direction;
	}

	public void setDirection(int direction) {
		this.direction = direction;
	}

	public int getValue() {
		return this.value;
	}

	public void setValue(int value) {
		this.value = value;
	}

	public int getIncrementTime( TGBeat beat ){
		if( this.value <= 0 ){
			return 0;
		}
		return Math.round( ( ( getShortestTime(beat) / 8.0f ) * ( 4.0f / this.value ) ) );
	}

	// the time of the shortest voice of the beat, a quarter at most; 0 when every voice is empty
	private static long getShortestTime( TGBeat beat ){
		long shortest = 0;
		for(int v = 0; v < beat.countVoices(); v ++){
			TGVoice voice = beat.getVoice( v );
			if( !voice.isEmpty() ){
				long time = Math.min(voice.getDuration().getTime(), TGDuration.QUARTER_TIME);
				shortest = ( shortest == 0 ? time : Math.min(shortest, time) );
			}
		}
		return shortest;
	}

	public TGStroke clone(TGFactory factory){
		TGStroke tgStroke = factory.newStroke();
		tgStroke.copyFrom(this);
		return tgStroke;
	}

	public void copyFrom(TGStroke stroke){
		this.setValue(stroke.getValue());
		this.setDirection(stroke.getDirection());
	}
}
