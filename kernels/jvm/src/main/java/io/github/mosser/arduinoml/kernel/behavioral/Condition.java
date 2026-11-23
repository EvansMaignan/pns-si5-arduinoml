package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Sensor;

/**
 * A sensor reading checked by a signal transition: "sensor is value".
 */
public class Condition {

	private Sensor sensor;
	private SIGNAL value;

	public Condition() {
	}

	public Condition(Sensor sensor, SIGNAL value) {
		this.sensor = sensor;
		this.value = value;
	}

	public Sensor getSensor() {
		return sensor;
	}

	public void setSensor(Sensor sensor) {
		this.sensor = sensor;
	}

	public SIGNAL getValue() {
		return value;
	}

	public void setValue(SIGNAL value) {
		this.value = value;
	}
}
