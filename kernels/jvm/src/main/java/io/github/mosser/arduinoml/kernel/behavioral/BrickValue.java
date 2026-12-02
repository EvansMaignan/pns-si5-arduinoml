package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.structural.DigitalBrick;

/**
 * The current value of a sensor or an actuator: HIGH or LOW.
 */
public class BrickValue extends MessagePart {

	/** A value is printed as "HIGH" or "LOW " (padded): always 4 columns. */
	public static final int WIDTH = 4;

	private DigitalBrick brick;

	public BrickValue() {
	}

	public BrickValue(DigitalBrick brick) {
		this.brick = brick;
	}

	public DigitalBrick getBrick() {
		return brick;
	}

	public void setBrick(DigitalBrick brick) {
		this.brick = brick;
	}

	@Override
	public int width() {
		return WIDTH;
	}
}
