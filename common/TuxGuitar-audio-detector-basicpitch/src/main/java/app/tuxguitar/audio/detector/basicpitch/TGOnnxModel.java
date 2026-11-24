package app.tuxguitar.audio.detector.basicpitch;

import java.nio.FloatBuffer;
import java.util.Collections;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

/**
 * Basic Pitch's model (nmp.onnx) run by ONNX Runtime on the CPU: a window in as serving_default_input_2:0 (1 × samples ×
 * 1), its note frames, onsets and contour out as StatefulPartitionedCall:1, :2 and :0 (1 × frames × bins), as
 * basic_pitch/inference.py's Model.predict names them. The only class that touches ONNX Runtime, loaded with it in the
 * note detector's own class loader. ONNX Runtime's telemetry is turned off before the model is loaded.
 */
final class TGOnnxModel implements TGBasicPitchModel {

	private final OrtEnvironment environment = OrtEnvironment.getEnvironment();
	private final OrtSession session;

	// ONNX Runtime told to send no telemetry first (see NOTE-DETECTOR-NOTICE.txt): TuxGuitar sends nothing about me
	TGOnnxModel(byte[] model) throws OrtException {
		this.environment.setTelemetry(false);
		this.session = this.environment.createSession(model, new OrtSession.SessionOptions());
	}

	public TGPitchOutput predict(float[] window) {
		try (OnnxTensor input = OnnxTensor.createTensor(this.environment, FloatBuffer.wrap(window), new long[] {1, window.length, 1});
			OrtSession.Result result = this.session.run(Collections.singletonMap("serving_default_input_2:0", input))) {
			return new TGPitchOutput(output(result, "StatefulPartitionedCall:1"), output(result, "StatefulPartitionedCall:2"), output(result, "StatefulPartitionedCall:0"));
		} catch (OrtException failed) {
			throw new IllegalStateException(failed);
		}
	}

	// the output named, of the window (the batch's one)
	private static float[][] output(OrtSession.Result result, String name) throws OrtException {
		return ((float[][][]) result.get(name).orElseThrow(() -> new IllegalStateException(name)).getValue())[0];
	}
}
