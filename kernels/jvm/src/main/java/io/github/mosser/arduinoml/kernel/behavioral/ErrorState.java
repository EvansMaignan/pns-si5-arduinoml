package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.generator.Visitor;

/**
 * Sink state with a numerical code: no action, no transition. Once entered,
 * every actuator is switched off and the error LED blinks the code forever.
 */
public class ErrorState extends State {

	private int code;

	public int getCode() {
		return code;
	}

	public void setCode(int code) {
		this.code = code;
	}

	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
