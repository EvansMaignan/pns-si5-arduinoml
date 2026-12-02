package io.github.mosser.arduinoml.kernel.structural;

import io.github.mosser.arduinoml.kernel.generator.Visitor;

/**
 * The red LED that signals errors: in an error state it blinks the error code,
 * pauses, and starts again. It is not an Actuator, so no action can drive it:
 * only the error states use it.
 */
public class ErrorLed extends DigitalBrick {
	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
