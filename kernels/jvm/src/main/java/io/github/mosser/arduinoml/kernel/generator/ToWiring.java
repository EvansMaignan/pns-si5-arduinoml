package io.github.mosser.arduinoml.kernel.generator;

import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.*;
import io.github.mosser.arduinoml.kernel.structural.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Quick and dirty visitor to support the generation of Wiring code
 */
public class ToWiring extends Visitor<StringBuffer> {
	enum PASS {ONE, TWO}


	public ToWiring() {
		this.result = new StringBuffer();
	}

	private void w(String s) {
		result.append(String.format("%s",s));
	}

	@Override
	public void visit(App app) {
		//first pass, create global vars
		context.put("pass", PASS.ONE);
		// The screen, if any: the states blank the lines they do not write, the errors clear it.
		context.remove("screen");
		for (Brick brick : app.getBricks()) {
			if (brick instanceof Screen) {
				context.put("screen", brick);
			}
		}
		w("// Wiring code generated from an ArduinoML model\n");
		w(String.format("// Application name: %s\n", app.getName())+"\n");

		w("long debounce = 200;\n");
		w("\nenum STATE {");
		String sep ="";
		List<State> states = new ArrayList<State>(app.getStates());
		states.addAll(app.getErrorStates());
		for(State state: states){
			w(sep);
			state.accept(this);
			sep=", ";
		}
		w("};\n");
		if (app.getInitial() != null) {
			w("STATE currentState = " + app.getInitial().getName()+";\n");
		}

		for(Brick brick: app.getBricks()){
			brick.accept(this);
		}
		if (!app.getErrorStates().isEmpty()) {
			stopActuators(app);
		}

		//second pass, setup and loop
		context.put("pass",PASS.TWO);
		w("\nvoid setup(){\n");
		for(Brick brick: app.getBricks()){
			brick.accept(this);
		}
		w("}\n");

		w("\nvoid loop() {\n");
		// Each sensor is read once per tick, before the conditions are tested:
		// every condition sees the same value, even when a pin changes while they
		// are evaluated (a bouncing button read twice could give HIGH then LOW).
		// A sensor shown on the screen is read the same way.
		for (Sensor sensor : readSensors(app)) {
			w(String.format("\tint %sValue = digitalRead(%d);\n", sensor.getName(), sensor.getPin()));
		}
		w("\tswitch(currentState){\n");
		for(State state: states){
			state.accept(this);
		}
		w("\t}\n" +
			"}");
	}

	@Override
	public void visit(Actuator actuator) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  pinMode(%d, OUTPUT); // %s [Actuator]\n", actuator.getPin(), actuator.getName()));
			return;
		}
	}


	// Exception throwing: the error LED blinks the code (3 blinks for error 3),
	// then stays off for a pause. blinkError blocks for one whole sequence:
	// an error state is a sink with nothing else to do, and loop() calls it
	// again, so the sequence repeats forever.
	@Override
	public void visit(ErrorLed errorLed) {
		if(context.get("pass") == PASS.ONE) {
			w("\nvoid blinkError(int code) {\n" +
				"\tfor (int i = 0; i < code; i++) {\n" +
				String.format("\t\tdigitalWrite(%d, HIGH);\n", errorLed.getPin()) +
				"\t\tdelay(200);\n" +
				String.format("\t\tdigitalWrite(%d, LOW);\n", errorLed.getPin()) +
				"\t\tdelay(200);\n" +
				"\t}\n" +
				"\tdelay(1000);\n" +
				"}\n");
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  pinMode(%d, OUTPUT); // %s [ErrorLed]\n", errorLed.getPin(), errorLed.getName()));
		}
	}

	// BUS 1 of the shield, wired as LiquidCrystal(rs, rw, enable, d4, d5, d6, d7).
	private static final String BUS_1_PINS = "2, 3, 4, 5, 6, 7, 8";

	@Override
	public void visit(Screen screen) {
		if(context.get("pass") == PASS.ONE) {
			w("\n#include <LiquidCrystal.h>\n");
			w(String.format("LiquidCrystal %s(%s); // BUS %d\n", screen.getName(), BUS_1_PINS, screen.getBus()));
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  %s.begin(%d, %d); // %s [Screen] on BUS %d\n", screen.getName(), Screen.COLUMNS, Screen.LINES, screen.getName(), screen.getBus()));
		}
	}

	// The message is rewritten on every tick, without clear(): writing the same
	// characters again does not flicker, and the brick values stay up to date.
	// Spaces fill the rest of the line, so a longer message written before
	// leaves nothing behind. A value always takes 4 columns ("HIGH" or "LOW "),
	// so the padding is known when the code is generated.
	@Override
	public void visit(Print print) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			String screen = print.getScreen().getName();
			w(String.format("\t\t\t%s.setCursor(0, %d);\n", screen, print.getLine() - 1));
			for (MessagePart part : print.getParts()) {
				w(String.format("\t\t\t%s.print(%s);\n", screen, part(part)));
			}
			int padding = Screen.COLUMNS - print.width();
			if (padding > 0) {
				w(String.format("\t\t\t%s.print(\"%s\");\n", screen, spaces(padding)));
			}
		}
	}

	// A brick is read with digitalRead. For an actuator it reads the output
	// pin back: on an Uno (AVR), it gives the level last written.
	private static String part(MessagePart part) {
		if (part instanceof Text) {
			return "\"" + ((Text) part).getValue().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
		}
		return String.format("%s == HIGH ? \"HIGH\" : \"LOW \"", value(((BrickValue) part).getBrick()));
	}

	// A sensor is read once per tick (see loop()), an actuator when it is shown.
	private static String value(Brick brick) {
		return brick instanceof Sensor ? brick.getName() + "Value" : String.format("digitalRead(%d)", ((DigitalBrick) brick).getPin());
	}

	/** Sensors read by at least one transition or shown on the screen, in declaration order. */
	private static List<Sensor> readSensors(App app) {
		Set<Brick> read = new HashSet<Brick>(sensorsOf(allTransitions(app)));
		for (NormalState state : app.getStates()) {
			for (Action action : state.getActions()) {
				if (action instanceof Print) {
					for (MessagePart part : ((Print) action).getParts()) {
						if (part instanceof BrickValue) {
							read.add(((BrickValue) part).getBrick());
						}
					}
				}
			}
		}
		List<Sensor> sensors = new ArrayList<Sensor>();
		for (Brick brick : app.getBricks()) {
			if (brick instanceof Sensor && read.contains(brick)) {
				sensors.add((Sensor) brick);
			}
		}
		return sensors;
	}

	private static List<Transition> allTransitions(App app) {
		List<Transition> transitions = new ArrayList<Transition>();
		for (NormalState state : app.getStates()) {
			transitions.addAll(state.getTransitions());
		}
		return transitions;
	}

	// A line that the state does not write is blanked: it would otherwise keep
	// the message of the previous state.
	private void blankLines(NormalState state, Screen screen) {
		Set<Integer> written = new HashSet<Integer>();
		for (Action action : state.getActions()) {
			if (action instanceof Print) {
				written.add(((Print) action).getLine());
			}
		}
		for (int line = 1; line <= Screen.LINES; line++) {
			if (!written.contains(line)) {
				w(String.format("\t\t\t%s.setCursor(0, %d);\n", screen.getName(), line - 1));
				w(String.format("\t\t\t%s.print(\"%s\");\n", screen.getName(), spaces(Screen.COLUMNS)));
			}
		}
	}

	private static String spaces(int count) {
		return new String(new char[count]).replace('\0', ' ');
	}

	// A blocked system should not keep a buzzer ringing: every actuator is
	// switched off in an error state.
	private void stopActuators(App app) {
		w("\nvoid stopActuators() {\n");
		for (Brick brick : app.getBricks()) {
			if (brick instanceof Actuator) {
				w(String.format("\tdigitalWrite(%d, LOW); // %s off\n", ((Actuator) brick).getPin(), brick.getName()));
			}
		}
		w("}\n");
	}

	@Override
	public void visit(Sensor sensor) {
		if(context.get("pass") == PASS.ONE) {
			w(String.format("\nboolean %sBounceGuard = false;\n", sensor.getName()));
			w(String.format("long %sLastDebounceTime = 0;\n", sensor.getName()));
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  pinMode(%d, INPUT);  // %s [Sensor]\n", sensor.getPin(), sensor.getName()));
			return;
		}
	}

	@Override
	public void visit(NormalState state) {
		if(context.get("pass") == PASS.ONE){
			w(state.getName());
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w("\t\tcase " + state.getName() + ":\n");
			for (Action action : state.getActions()) {
				action.accept(this);
			}
			Screen screen = (Screen) context.get("screen");
			if (screen != null) {
				blankLines(state, screen);
			}

			// Refresh the bounce guard of every sensor read in this state, once, before the tests.
			for (Sensor sensor : sensorsOf(state.getTransitions())) {
				w(String.format("\t\t\t%sBounceGuard = millis() - %sLastDebounceTime > debounce;\n",
						sensor.getName(), sensor.getName()));
			}
			// The first transition is an "if", the next ones "else if": one transition fires per loop.
			context.put("firstTransition", true);
			for (Transition transition : state.getTransitions()) {
				transition.accept(this);
			}
			// Always written: without it, a state with no transition would fall through to the next case.
			w("\t\tbreak;\n");
			return;
		}

	}

	@Override
	public void visit(Transition transition) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			String keyword = Boolean.TRUE.equals(context.get("firstTransition")) ? "if" : "else if";
			context.put("firstTransition", false);

			// The transition fires only when its condition holds and none of the sensors it reads has bounced recently.
			Condition condition = transition.getCondition();
			List<Sensor> sensors = sensorsOf(java.util.Collections.singletonList(transition));
			StringBuilder test = new StringBuilder(precedence(condition) < 2 ? "(" + condition(condition) + ")" : condition(condition));
			for (Sensor sensor : sensors) {
				test.append(" && ").append(sensor.getName()).append("BounceGuard");
			}
			w(String.format("\t\t\t%s( %s) {\n", keyword, test));
			for (Sensor sensor : sensors) {
				w(String.format("\t\t\t\t%sLastDebounceTime = millis();\n", sensor.getName()));
			}
			w("\t\t\t\tcurrentState = " + transition.getNext().getName() + ";\n");
			// An error is shown by the LED only: the screen is cleared once, when
			// the error is entered, so that no message of the last state stays on it.
			Screen screen = (Screen) context.get("screen");
			if (screen != null && transition.getNext() instanceof ErrorState) {
				w("\t\t\t\t" + screen.getName() + ".clear();\n");
			}
			w("\t\t\t}\n");
			return;
		}
	}

	/** Distinct sensors read by the transitions, in order of appearance. */
	private static List<Sensor> sensorsOf(List<Transition> transitions) {
		Set<Sensor> sensors = new LinkedHashSet<Sensor>();
		for (Transition transition : transitions) {
			addSensors(transition.getCondition(), sensors);
		}
		return new ArrayList<Sensor>(sensors);
	}

	private static void addSensors(Condition condition, Set<Sensor> sensors) {
		if (condition instanceof SensorCondition) {
			sensors.add(((SensorCondition) condition).getSensor());
		} else if (condition instanceof NotCondition) {
			addSensors(((NotCondition) condition).getOperand(), sensors);
		} else if (condition instanceof AndCondition) {
			addSensors(((AndCondition) condition).getLeft(), sensors);
			addSensors(((AndCondition) condition).getRight(), sensors);
		} else if (condition instanceof OrCondition) {
			addSensors(((OrCondition) condition).getLeft(), sensors);
			addSensors(((OrCondition) condition).getRight(), sensors);
		}
	}

	/** Binding strength of each operator, from the loosest: or (||) < and (&&) < not < sensor read. */
	private static int precedence(Condition condition) {
		if (condition instanceof OrCondition) return 1;
		if (condition instanceof AndCondition) return 2;
		if (condition instanceof NotCondition) return 3;
		return 4;
	}

	/** Compiles a condition to a C boolean expression, with parentheses only where the precedence needs them. */
	private static String condition(Condition condition) {
		if (condition instanceof SensorCondition) {
			SensorCondition read = (SensorCondition) condition;
			return String.format("%sValue == %s", read.getSensor().getName(), read.getValue());
		}
		if (condition instanceof NotCondition) {
			Condition negated = ((NotCondition) condition).getOperand();
			if (negated instanceof SensorCondition) {
				SensorCondition read = (SensorCondition) negated;
				return String.format("%sValue != %s", read.getSensor().getName(), read.getValue());
			}
			// In C, ! binds tighter than == and !=, so its operand is always parenthesized.
			return "!(" + condition(negated) + ")";
		}
		boolean or = condition instanceof OrCondition;
		Condition left = or ? ((OrCondition) condition).getLeft() : ((AndCondition) condition).getLeft();
		Condition right = or ? ((OrCondition) condition).getRight() : ((AndCondition) condition).getRight();
		return operand(left, precedence(condition)) + (or ? " || " : " && ") + operand(right, precedence(condition));
	}

	private static String operand(Condition child, int min) {
		return precedence(child) < min ? "(" + condition(child) + ")" : condition(child);
	}

	// No transition is generated: the sketch stays in this state forever.
	@Override
	public void visit(ErrorState state) {
		if(context.get("pass") == PASS.ONE){
			w(state.getName());
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w("\t\tcase " + state.getName() + ":\n");
			w("\t\t\tstopActuators();\n");
			w(String.format("\t\t\tblinkError(%d);\n", state.getCode()));
			w("\t\tbreak;\n");
		}
	}

	@Override
	public void visit(WriteAction action) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("\t\t\tdigitalWrite(%d,%s);\n",action.getActuator().getPin(),action.getValue()));
			return;
		}
	}

}
