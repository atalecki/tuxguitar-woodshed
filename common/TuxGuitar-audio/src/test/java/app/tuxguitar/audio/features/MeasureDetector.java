package app.tuxguitar.audio.features;

import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

/**
 * Measures the real note detector (src/test/resources/measure; not a specification), as the @detector scenarios run
 * it: not named Test*, so only mvn test -Dtest=MeasureDetector runs it. Writes target/detector-accuracy.txt.
 */
@Suite
@IncludeEngines("cucumber")
@SelectPackages("measure")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "app.tuxguitar.audio.features")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "summary")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "not @planned")
public class MeasureDetector {
}
