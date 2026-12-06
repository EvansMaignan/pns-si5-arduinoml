package main.groovy.groovuinoml.dsl;

import java.util.*;

import groovy.lang.Binding;
import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.NamedElement;
import io.github.mosser.arduinoml.kernel.behavioral.*;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.Actuator;
import io.github.mosser.arduinoml.kernel.structural.Brick;
import io.github.mosser.arduinoml.kernel.structural.DigitalBrick;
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

	// A second element with the same name would replace the first one in the
	// script, and the error would show up later, far from its cause.
	private void declare(String name, Object element) {
		if (this.binding.hasVariable(name)) {
			throw new InvalidModelException(Collections.singletonList("'" + name + "' is already used: each name can be declared once."));
		}
		this.binding.setVariable(name, element);
	}

	public void createSensor(String name, Integer pinNumber) {
		Sensor sensor = new Sensor();
		sensor.setName(name);
		sensor.setPin(pinNumber);
		this.bricks.add(sensor);
		declare(name, sensor);
//		System.out.println("> sensor " + name + " on pin " + pinNumber);
	}
	
	public void createActuator(String name, Integer pinNumber) {
		Actuator actuator = new Actuator();
		actuator.setName(name);
		actuator.setPin(pinNumber);
		this.bricks.add(actuator);
		declare(name, actuator);
	}
	
	public void createErrorLed(String name, Integer pinNumber) {
		ErrorLed errorLed = new ErrorLed();
		errorLed.setName(name);
		errorLed.setPin(pinNumber);
		this.bricks.add(errorLed);
		declare(name, errorLed);
	}

	public void createScreen(String name, Integer bus) {
		Screen screen = new Screen();
		screen.setName(name);
		screen.setBus(bus);
		this.bricks.add(screen);
		declare(name, screen);
	}

	public void createErrorState(String name, Integer code) {
		ErrorState state = new ErrorState();
		state.setName(name);
		state.setCode(code);
		this.errorStates.add(state);
		declare(name, state);
	}

	public void createState(String name, List<Action> actions) {
		NormalState state = new NormalState();
		state.setName(name);
		state.setActions(actions);
		this.states.add(state);
		declare(name, state);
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
	// Pins taken by each bus of the shield (the whole bus, from its datasheet).
	private static final Map<Integer, List<Integer>> BUS_PINS = Collections.singletonMap(1, Arrays.asList(2, 3, 4, 5, 6, 7, 8, 9));

	// Names the sketch already uses: an element with one of them would not compile.
	// Same list as RESERVED in the Langium validator.
	private static final Set<String> RESERVED = new HashSet<String>(Arrays.asList(
		"setup", "loop", "debounce", "currentState", "STATE", "stopActuators", "blinkError",
		"HIGH", "LOW", "INPUT", "OUTPUT", "boolean", "byte", "word", "String", "LiquidCrystal",
		"millis", "delay", "digitalRead", "digitalWrite", "pinMode",
		"auto", "bool", "break", "case", "char", "class", "const", "continue", "default", "delete", "do",
		"double", "else", "enum", "extern", "false", "float", "for", "goto", "if", "inline", "int", "long",
		"new", "operator", "private", "protected", "public", "register", "return", "short", "signed",
		"sizeof", "static", "struct", "switch", "template", "this", "throw", "true", "try", "typedef",
		"union", "unsigned", "virtual", "void", "volatile", "while"));

	// Variables the sketch declares for each sensor.
	private static final List<String> SENSOR_SUFFIXES = Arrays.asList("Value", "BounceGuard", "LastDebounceTime");

	// Beyond this, the blinks of an error code are hard to count by eye.
	private static final int MAX_BLINKS = 9;

	/**
	 * Checks that the model can run on the board, with the same rules as the
	 * external DSL. Every problem is collected before reporting: the warnings
	 * are printed, the errors thrown.
	 */
	public void validate() {
		List<String> errors = new ArrayList<String>();
		List<String> warnings = new ArrayList<String>();

		if (states.isEmpty()) {
			errors.add("The model has no state.");
		}
		if (initialState == null) {
			errors.add("The initial state is not set (initial <state>).");
		}

		// Names: the duplicates are refused by declare(), the sketch's own names here.
		Set<String> generated = new HashSet<String>();
		for (Brick brick : bricks) {
			if (brick instanceof Sensor) {
				for (String suffix : SENSOR_SUFFIXES) {
					generated.add(brick.getName() + suffix);
				}
			}
		}
		List<NamedElement> elements = new ArrayList<NamedElement>(bricks);
		elements.addAll(states);
		elements.addAll(errorStates);
		for (NamedElement element : elements) {
			if (RESERVED.contains(element.getName()) || generated.contains(element.getName())) {
				errors.add("'" + element.getName() + "' is reserved: the generated sketch already uses this name.");
			}
		}

		// Bricks: one screen at most, on a supported bus, then one brick per pin.
		// The screen comes first, so the pins of its bus are reserved.
		Map<Integer, Brick> owners = new HashMap<Integer, Brick>();
		List<Screen> screens = new ArrayList<Screen>();
		List<ErrorLed> errorLeds = new ArrayList<ErrorLed>();
		for (Brick brick : bricks) {
			if (brick instanceof Screen) {
				Screen screen = (Screen) brick;
				screens.add(screen);
				if (screens.size() > 1) {
					errors.add("Screen '" + screen.getName() + "': only one screen can be declared.");
				}
				if (!BUS_PINS.containsKey(screen.getBus())) {
					errors.add("Screen '" + screen.getName() + "': only BUS 1 is supported.");
				} else {
					for (int pin : BUS_PINS.get(screen.getBus())) {
						owners.put(pin, screen);
					}
				}
			} else if (brick instanceof ErrorLed) {
				errorLeds.add((ErrorLed) brick);
				if (errorLeds.size() > 1) {
					errors.add("Error LED '" + brick.getName() + "': only one error LED can be declared.");
				}
			}
		}
		for (Brick brick : bricks) {
			if (!(brick instanceof DigitalBrick)) {
				continue;
			}
			int pin = ((DigitalBrick) brick).getPin();
			// The Uno has 20 digital pins (A0 to A5 are 14 to 19); 0 and 1 are also the serial port used by the upload.
			if (pin < 0 || pin > 19) {
				errors.add("'" + brick.getName() + "': pin " + pin + " does not exist: the digital pins of the Arduino Uno are 0 to 19, A0 to A5 being 14 to 19.");
				continue;
			}
			if (pin <= 1) {
				warnings.add("'" + brick.getName() + "': pin " + pin + " is the serial " + (pin == 0 ? "RX" : "TX") + " line: it is shared with the USB upload.");
			}
			Brick owner = owners.get(pin);
			if (owner == null) {
				owners.put(pin, brick);
			} else if (owner instanceof Screen) {
				errors.add("'" + brick.getName() + "': pin " + pin + " is reserved by the screen '" + owner.getName() + "' (BUS " + ((Screen) owner).getBus() + ").");
			} else {
				errors.add("'" + brick.getName() + "': pin " + pin + " is already used by '" + owner.getName() + "'.");
			}
		}

		// States: each one does something and has a way out.
		Set<State> targets = new HashSet<State>();
		Set<Screen> written = new HashSet<Screen>();
		for (NormalState state : states) {
			String where = "State '" + state.getName() + "': ";
			if (state.getActions().isEmpty()) {
				errors.add(where + "it has no action.");
			}
			if (state.getTransitions().isEmpty()) {
				errors.add(where + "it has no transition.");
			}
			for (Transition transition : state.getTransitions()) {
				targets.add(transition.getNext());
				if (transition.getCondition() == null) {
					errors.add(where + "the transition to '" + transition.getNext().getName() + "' has no condition (when <sensor> becomes <signal>).");
				}
			}
			checkConditions(state, where, errors, warnings);
			// Each actuator gets one value and each line of the screen one
			// message: a second one would overwrite the first on every tick.
			Set<String> set = new HashSet<String>();
			for (Action action : state.getActions()) {
				if (action instanceof WriteAction) {
					String actuator = ((WriteAction) action).getActuator().getName();
					if (!set.add(actuator)) {
						errors.add(where + "'" + actuator + "' is already set in this state.");
					}
				} else if (action instanceof Print) {
					Print print = (Print) action;
					written.add(print.getScreen());
					String line = print.getScreen().getName() + " line " + print.getLine();
					if (!set.add(line)) {
						errors.add(where + "'" + line + "' is already written in this state.");
					}
					if (print.getParts().isEmpty()) {
						errors.add(where + "'" + line + "' has nothing to show: give at least one text or brick.");
					}
					if (print.getLine() < 1 || print.getLine() > Screen.LINES) {
						errors.add(where + "the screen has lines 1 to " + Screen.LINES + ", not " + print.getLine() + ".");
					}
					if (print.width() > Screen.COLUMNS) {
						errors.add(where + "a message takes " + print.width() + " columns, the screen has " + Screen.COLUMNS
								+ " (each brick value takes " + BrickValue.WIDTH + ").");
					}
					// The ErrorLed is only lit in an error state, where the screen is blank.
					for (MessagePart part : print.getParts()) {
						// The LCD only has ASCII glyphs, and an accent takes 2 bytes in the sketch.
						if (part instanceof Text && !((Text) part).getValue().matches("[\\x20-\\x7E]*")) {
							errors.add(where + "a message can only use printable ASCII characters (no accent): the screen cannot show the others.");
						}
						if (part instanceof BrickValue && ((BrickValue) part).getBrick() instanceof ErrorLed) {
							errors.add(where + "'" + ((BrickValue) part).getBrick().getName() + "' is the error LED: only a sensor or an actuator can be shown.");
						}
					}
				}
			}
		}
		for (Screen screen : screens) {
			if (!written.contains(screen)) {
				warnings.add("Screen '" + screen.getName() + "' is written by no state: it stays blank.");
			}
		}

		// Errors: a positive and unique code, an LED to blink it, a way in.
		if (!errorStates.isEmpty() && errorLeds.isEmpty()) {
			errors.add("Error states need an error LED to blink their code (errorLed \"name\" pin n).");
		}
		if (errorStates.isEmpty()) {
			for (ErrorLed errorLed : errorLeds) {
				warnings.add("Error LED '" + errorLed.getName() + "' is used by no error state.");
			}
		}
		Set<Integer> codes = new HashSet<Integer>();
		for (ErrorState state : errorStates) {
			String where = "Error '" + state.getName() + "': ";
			if (state.getCode() < 1) {
				errors.add(where + "an error code must be at least 1.");
			} else if (!codes.add(state.getCode())) {
				errors.add(where + "code " + state.getCode() + " is already used by another error state.");
			}
			if (state.getCode() > MAX_BLINKS) {
				warnings.add(where + "code " + state.getCode() + " means " + state.getCode() + " blinks in a row: hard to count, keep codes up to " + MAX_BLINKS + ".");
			}
			if (!targets.contains(state)) {
				warnings.add(where + "it is never reached.");
			}
		}

		for (String warning : warnings) {
			System.err.println("warning: " + warning);
		}
		if (!errors.isEmpty()) {
			throw new InvalidModelException(errors);
		}
	}

	/** Names of the sensors a condition reads, each once, in reading order. */
	private static List<String> sensorsOf(Condition condition) {
		Set<String> names = new LinkedHashSet<String>();
		collectSensors(condition, names);
		return new ArrayList<String>(names);
	}

	private static void collectSensors(Condition condition, Set<String> names) {
		if (condition instanceof SensorCondition) {
			names.add(((SensorCondition) condition).getSensor().getName());
		} else if (condition instanceof NotCondition) {
			collectSensors(((NotCondition) condition).getOperand(), names);
		} else if (condition instanceof AndCondition) {
			collectSensors(((AndCondition) condition).getLeft(), names);
			collectSensors(((AndCondition) condition).getRight(), names);
		} else if (condition instanceof OrCondition) {
			collectSensors(((OrCondition) condition).getLeft(), names);
			collectSensors(((OrCondition) condition).getRight(), names);
		}
	}

	/** Value of a condition for one row of the truth table (true = HIGH). */
	private static boolean evaluate(Condition condition, Map<String, Boolean> inputs) {
		if (condition instanceof SensorCondition) {
			SensorCondition read = (SensorCondition) condition;
			return inputs.get(read.getSensor().getName()) == (read.getValue() == SIGNAL.HIGH);
		}
		if (condition instanceof NotCondition) {
			return !evaluate(((NotCondition) condition).getOperand(), inputs);
		}
		if (condition instanceof OrCondition) {
			return evaluate(((OrCondition) condition).getLeft(), inputs) || evaluate(((OrCondition) condition).getRight(), inputs);
		}
		AndCondition and = (AndCondition) condition;
		return evaluate(and.getLeft(), inputs) && evaluate(and.getRight(), inputs);
	}

	/** Every row of the truth table of the given sensors: 2^n rows, each sensor HIGH or LOW. */
	private static List<Map<String, Boolean>> truthTable(List<String> sensors) {
		List<Map<String, Boolean>> rows = new ArrayList<Map<String, Boolean>>();
		for (int row = 0; row < 1 << sensors.size(); row++) {
			Map<String, Boolean> inputs = new HashMap<String, Boolean>();
			for (int i = 0; i < sensors.size(); i++) {
				inputs.put(sensors.get(i), (row >> i & 1) == 1);
			}
			rows.add(inputs);
		}
		return rows;
	}

	/**
	 * Checks the conditions of the transitions of a state with their truth table,
	 * as the Langium validator does: sensors are HIGH or LOW, so trying every
	 * combination of the sensors a condition reads decides exactly whether it can
	 * be true. A model has at most a few sensors, so the 2^n rows stay cheap.
	 * The script has no line numbers: a transition is named by its rank in the
	 * state and its target ("transition 2, to 's1'"), so two transitions to the
	 * same state are told apart.
	 */
	private static void checkConditions(NormalState state, String where, List<String> errors, List<String> warnings) {
		// Each condition alone: never true is a dead transition (error),
		// always true fires on every tick once the debounce delay is over.
		List<Transition> live = new ArrayList<Transition>();
		for (Transition transition : state.getTransitions()) {
			Condition condition = transition.getCondition();
			if (condition == null) {
				continue;
			}
			boolean canBeTrue = false, canBeFalse = false;
			for (Map<String, Boolean> inputs : truthTable(sensorsOf(condition))) {
				if (evaluate(condition, inputs)) {
					canBeTrue = true;
				} else {
					canBeFalse = true;
				}
			}
			String target = name(state, transition);
			if (!canBeTrue) {
				errors.add(where + "the condition of " + target + " can never be true: it never fires.");
				continue;
			}
			if (!canBeFalse) {
				warnings.add(where + "the condition of " + target + " is always true: it fires as soon as the state is entered (once the debounce delay is over).");
			}
			live.add(transition);
		}
		// Each pair: the generated code tests the transitions in the order they
		// are written (if / else if), so the first true one wins. Two transitions
		// to the same state lead to the same place whichever wins: no warning.
		for (int j = 0; j < live.size(); j++) {
			Transition later = live.get(j);
			for (Transition earlier : live.subList(0, j)) {
				if (earlier.getNext() == later.getNext()) {
					continue;
				}
				Set<String> sensors = new LinkedHashSet<String>(sensorsOf(earlier.getCondition()));
				sensors.addAll(sensorsOf(later.getCondition()));
				boolean both = false, shadowed = true;
				for (Map<String, Boolean> inputs : truthTable(new ArrayList<String>(sensors))) {
					boolean e = evaluate(earlier.getCondition(), inputs), l = evaluate(later.getCondition(), inputs);
					both |= e && l;
					shadowed &= !l || e;
				}
				if (!both) {
					continue;
				}
				String target = name(state, later);
				String first = name(state, earlier);
				warnings.add(where + (shadowed
						? target + " never fires: whenever its condition is true, so is the one of " + first + ", written before it, which wins."
						: "the condition of " + target + " can be true at the same time as the one of " + first + ": the first one written wins."));
				break;
			}
		}
	}

	/** A transition named by its rank in its state and its target: "transition 2, to 's1'". */
	private static String name(NormalState state, Transition transition) {
		return "transition " + (state.getTransitions().indexOf(transition) + 1) + ", to '" + transition.getNext().getName() + "'";
	}

	public Object generateCode(String appName) {
		validate();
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
