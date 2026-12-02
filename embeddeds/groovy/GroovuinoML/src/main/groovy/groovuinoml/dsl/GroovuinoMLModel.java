package main.groovy.groovuinoml.dsl;

import java.util.*;

import groovy.lang.Binding;
import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.*;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.Actuator;
import io.github.mosser.arduinoml.kernel.structural.Brick;
import io.github.mosser.arduinoml.kernel.structural.ErrorLed;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Screen;
import io.github.mosser.arduinoml.kernel.structural.Sensor;

public class GroovuinoMLModel {
	private List<Brick> bricks;
	private List<NormalState> states;
	private List<ErrorState> errorStates;
	private NormalState initialState;
	
	private Binding binding;
	
	public GroovuinoMLModel(Binding binding) {
		this.bricks = new ArrayList<Brick>();
		this.states = new ArrayList<NormalState>();
		this.errorStates = new ArrayList<ErrorState>();
		this.binding = binding;
	}
	
	public void createSensor(String name, Integer pinNumber) {
		Sensor sensor = new Sensor();
		sensor.setName(name);
		sensor.setPin(pinNumber);
		this.bricks.add(sensor);
		this.binding.setVariable(name, sensor);
//		System.out.println("> sensor " + name + " on pin " + pinNumber);
	}
	
	public void createActuator(String name, Integer pinNumber) {
		Actuator actuator = new Actuator();
		actuator.setName(name);
		actuator.setPin(pinNumber);
		this.bricks.add(actuator);
		this.binding.setVariable(name, actuator);
	}
	
	public void createErrorLed(String name, Integer pinNumber) {
		ErrorLed errorLed = new ErrorLed();
		errorLed.setName(name);
		errorLed.setPin(pinNumber);
		this.bricks.add(errorLed);
		this.binding.setVariable(name, errorLed);
	}

	public void createScreen(String name, Integer bus) {
		Screen screen = new Screen();
		screen.setName(name);
		screen.setBus(bus);
		this.bricks.add(screen);
		this.binding.setVariable(name, screen);
	}

	public void createErrorState(String name, Integer code) {
		ErrorState state = new ErrorState();
		state.setName(name);
		state.setCode(code);
		this.errorStates.add(state);
		this.binding.setVariable(name, state);
	}

	public void createState(String name, List<Action> actions) {
		NormalState state = new NormalState();
		state.setName(name);
		state.setActions(actions);
		this.states.add(state);
		this.binding.setVariable(name, state);
	}
	
	public Transition createTransition(NormalState from, State to) {
		Transition transition = new Transition();
		transition.setNext(to);
		from.addTransition(transition);
		return transition;
	}

	/**
	 * Builds the condition tree of "a and b or c and d": each inner list is joined
	 * by and, then the lists by or, both from the left. "and" binds tighter than
	 * "or", as in the external DSL: the tree is the same as the one Langium parses.
	 */
	public static Condition disjunction(List<List<SensorCondition>> conjunctions) {
		Condition result = null;
		for (List<SensorCondition> conjunction : conjunctions) {
			Condition and = null;
			for (SensorCondition read : conjunction) {
				and = and == null ? read : new AndCondition(and, read);
			}
			result = result == null ? and : new OrCondition(result, and);
		}
		return result;
	}
	
	public void setInitialState(NormalState state) {
		this.initialState = state;
	}
	
	@SuppressWarnings("rawtypes")
	public Object generateCode(String appName) {
		App app = new App();
		app.setName(appName);
		app.setBricks(this.bricks);
		app.setStates(this.states);
		app.setErrorStates(this.errorStates);
		app.setInitial(this.initialState);
		Visitor codeGenerator = new ToWiring();
		app.accept(codeGenerator);
		
		return codeGenerator.getResult();
	}
}
