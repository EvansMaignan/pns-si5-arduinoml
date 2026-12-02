package io.github.mosser.arduinoml.kernel.structural;

import io.github.mosser.arduinoml.kernel.generator.Visitor;

/**
 * An LCD screen (16x2) plugged on a bus of the shield. The bus pins are
 * reserved: no other brick can use them. Only BUS 1 (D2 to D9) is supported.
 */
public class Screen extends Brick {

	public static final int COLUMNS = 16;
	public static final int LINES = 2;

	private int bus;

	public int getBus() {
		return bus;
	}

	public void setBus(int bus) {
		this.bus = bus;
	}

	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
