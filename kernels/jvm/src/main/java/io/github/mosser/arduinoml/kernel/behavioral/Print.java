package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.Screen;

import java.util.ArrayList;
import java.util.List;

/**
 * Writes a message on one line of the screen (line 1 by default), made of
 * constant texts and of the current value of digital bricks.
 */
public class Print extends Action {

	private Screen screen;
	private int line = 1;
	private List<MessagePart> parts = new ArrayList<MessagePart>();

	public Screen getScreen() {
		return screen;
	}

	public void setScreen(Screen screen) {
		this.screen = screen;
	}

	public int getLine() {
		return line;
	}

	public void setLine(int line) {
		this.line = line;
	}

	public List<MessagePart> getParts() {
		return parts;
	}

	public void setParts(List<MessagePart> parts) {
		this.parts = parts;
	}

	/** Number of columns the message takes on the screen. */
	public int width() {
		int width = 0;
		for (MessagePart part : parts) {
			width += part.width();
		}
		return width;
	}

	@Override
	public void accept(Visitor visitor) {
		visitor.visit(this);
	}
}
