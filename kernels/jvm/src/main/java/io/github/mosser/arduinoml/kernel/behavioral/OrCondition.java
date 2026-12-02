package io.github.mosser.arduinoml.kernel.behavioral;

/**
 * True when at least one operand is true.
 */
public class OrCondition extends Condition {

	private Condition left;
	private Condition right;

	public OrCondition() {
	}

	public OrCondition(Condition left, Condition right) {
		this.left = left;
		this.right = right;
	}

	public Condition getLeft() {
		return left;
	}

	public void setLeft(Condition left) {
		this.left = left;
	}

	public Condition getRight() {
		return right;
	}

	public void setRight(Condition right) {
		this.right = right;
	}
}
