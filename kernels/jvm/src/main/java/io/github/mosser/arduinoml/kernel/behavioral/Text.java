package io.github.mosser.arduinoml.kernel.behavioral;

/**
 * A constant text, written as is.
 */
public class Text extends MessagePart {

	private String value;

	public Text() {
	}

	public Text(String value) {
		this.value = value;
	}

	public String getValue() {
		return value;
	}

	public void setValue(String value) {
		this.value = value;
	}

	@Override
	public int width() {
		return value.length();
	}
}
