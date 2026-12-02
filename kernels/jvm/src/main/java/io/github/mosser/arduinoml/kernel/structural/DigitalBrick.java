package io.github.mosser.arduinoml.kernel.structural;

/**
 * A brick plugged on one digital pin.
 */
public abstract class DigitalBrick extends Brick {

	private int pin;

	public int getPin() {
		return pin;
	}

	public void setPin(int pin) {
		this.pin = pin;
	}
}
