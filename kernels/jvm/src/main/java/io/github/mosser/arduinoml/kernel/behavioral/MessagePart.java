package io.github.mosser.arduinoml.kernel.behavioral;

/**
 * A piece of a message written on the screen.
 */
public abstract class MessagePart {

	/** Number of columns this part takes on the screen. */
	public abstract int width();
}
