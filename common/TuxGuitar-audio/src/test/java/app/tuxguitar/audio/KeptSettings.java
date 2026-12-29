package app.tuxguitar.audio;

import java.util.HashMap;
import java.util.Map;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;
import app.tuxguitar.util.properties.TGPropertiesManager;

/**
 * TuxGuitar's settings files, in memory: what a module saves is what it reads the next time, also once TuxGuitar was
 * started again.
 */
public final class KeptSettings {

	// per module, its settings
	private final Map<String, Map<String, String>> files = new HashMap<String, Map<String, String>>();

	private KeptSettings() {
	}

	public static void install(TGContext context) {
		KeptSettings kept = new KeptSettings();
		TGPropertiesManager manager = TGPropertiesManager.getInstance(context);
		manager.setPropertiesFactory(MapProperties::new);
		manager.addPropertiesReader(TGConfigManager.RESOURCE, (properties, module) -> kept.files.getOrDefault(module, Map.of()).forEach(properties::setValue));
		manager.addPropertiesWriter(TGConfigManager.RESOURCE, (properties, module) -> {
			Map<String, String> file = new HashMap<String, String>();
			properties.getStringKeys().forEach(key -> file.put(key, properties.getValue(key)));
			kept.files.put(module, file);
		});
	}
}
