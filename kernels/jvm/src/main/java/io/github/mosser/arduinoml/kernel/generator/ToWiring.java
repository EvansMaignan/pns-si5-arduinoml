package io.github.mosser.arduinoml.kernel.generator;

import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.*;
import io.github.mosser.arduinoml.kernel.structural.*;

import java.util.ArrayList;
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

		w("\nvoid loop() {\n" +
			"\tswitch(currentState){\n");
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
			return String.format("digitalRead(%d) == %s", read.getSensor().getPin(), read.getValue());
		}
		if (condition instanceof NotCondition) {
			Condition negated = ((NotCondition) condition).getOperand();
			if (negated instanceof SensorCondition) {
				SensorCondition read = (SensorCondition) negated;
				return String.format("digitalRead(%d) != %s", read.getSensor().getPin(), read.getValue());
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
