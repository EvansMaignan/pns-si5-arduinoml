package io.github.mosser.arduinoml.kernel.behavioral;

/**
 * True when its operand is false.
 */
public class NotCondition extends Condition {

	private Condition operand;

	public NotCondition() {
	}

	public NotCondition(Condition operand) {
		this.operand = operand;
	}

	public Condition getOperand() {
		return operand;
	}

	public void setOperand(Condition operand) {
		this.operand = operand;
	}
}
