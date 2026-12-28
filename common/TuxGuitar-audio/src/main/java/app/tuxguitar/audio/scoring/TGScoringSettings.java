package app.tuxguitar.audio.scoring;

import java.util.Arrays;

import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * Scoring my takes and its preset as TuxGuitar's settings remember them (not the song): audio.scoring.on (off when
 * none) and audio.scoring.preset, the preset's name in capitals (Normal when none, or one TuxGuitar does not know).
 * Immutable.
 */
public final class TGScoringSettings {

	public static final String ON = "audio.scoring.on";
	public static final String PRESET = "audio.scoring.preset";

	private final boolean on;
	private final TGScoringPreset preset;

	public TGScoringSettings(boolean on, TGScoringPreset preset) {
		this.on = on;
		this.preset = preset;
	}

	public static TGScoringSettings read(TGConfigManager config) {
		return new TGScoringSettings(config.getBooleanValue(ON, false), preset(config.getStringValue(PRESET, null)));
	}

	// the preset of the name, Normal when it is no preset's
	static TGScoringPreset preset(String name) {
		return Arrays.stream(TGScoringPreset.values()).filter(preset -> preset.name().equals(name)).findFirst().orElse(TGScoringPreset.NORMAL);
	}

	public void write(TGConfigManager config) {
		config.setValue(ON, this.on);
		config.setValue(PRESET, this.preset.name());
	}

	public boolean isOn() {
		return this.on;
	}

	public TGScoringPreset getPreset() {
		return this.preset;
	}
}
