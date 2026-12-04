package main.groovy.groovuinoml.dsl

import io.github.mosser.arduinoml.kernel.behavioral.Action
import io.github.mosser.arduinoml.kernel.behavioral.BrickValue
import io.github.mosser.arduinoml.kernel.behavioral.NormalState
import io.github.mosser.arduinoml.kernel.behavioral.Print
import io.github.mosser.arduinoml.kernel.behavioral.SensorCondition
import io.github.mosser.arduinoml.kernel.behavioral.State
import io.github.mosser.arduinoml.kernel.behavioral.Text
import io.github.mosser.arduinoml.kernel.behavioral.WriteAction
import io.github.mosser.arduinoml.kernel.structural.Actuator
import io.github.mosser.arduinoml.kernel.structural.DigitalBrick
import io.github.mosser.arduinoml.kernel.structural.Screen
import io.github.mosser.arduinoml.kernel.structural.Sensor
import io.github.mosser.arduinoml.kernel.structural.SIGNAL

abstract class GroovuinoMLBasescript extends Script {
	// sensor "name" pin n
	def sensor(String name) {
		[pin: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createSensor(name, n) },
		onPin: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createSensor(name, n)}]
	}
	
	// actuator "name" pin n
	def actuator(String name) {
		[pin: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createActuator(name, n) }]
	}
	
	// errorLed "name" pin n
	def errorLed(String name) {
		[pin: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createErrorLed(name, n) }]
	}

	// error "name" code n: a sink state, the error LED blinks the code forever
	def error(String name) {
		[code: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createErrorState(name, n) }]
	}

	// screen "name" bus n
	def screen(String name) {
		[bus: { n -> ((GroovuinoMLBinding)this.getBinding()).getGroovuinoMLModel().createScreen(name, n) }]
	}

	// state "name" means action [and action]*n, where an action is
	//   actuator becomes signal
	//   screen [line n] shows part, part...   (a part is a "text" or a brick, shown by its value)
	def state(String name) {
		List<Action> actions = new ArrayList<Action>()
		((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().createState(name, actions)
		// recursive closure to allow multiple and statements
		def closure
		closure = { brick ->
			def target = brick instanceof String ? ((GroovuinoMLBinding)this.getBinding()).getVariable(brick) : brick
			def print = { int line, Object[] parts ->
				Print print = new Print()
				print.setScreen((Screen) expect(target, Screen, "a screen", "shows a message"))
				print.setLine(line)
				// a quoted text is shown as is, a brick by its value
				parts.each { part -> print.getParts().add(part instanceof CharSequence ? new Text(part.toString()) : new BrickValue((DigitalBrick) expect(part, DigitalBrick, "a sensor or an actuator", "is shown by its value"))) }
				actions.add(print)
				[and: closure]
			}
			[becomes: { signal ->
				WriteAction action = new WriteAction()
				action.setActuator((Actuator) expect(target, Actuator, "an actuator", "becomes high or low"))
				action.setValue(signal instanceof String ? (SIGNAL)((GroovuinoMLBinding)this.getBinding()).getVariable(signal) : (SIGNAL)signal)
				actions.add(action)
				[and: closure]
			},
			shows: { Object[] parts -> print(1, parts) },
			line: { n -> [shows: { Object[] parts -> print(n, parts) }] }]
		}
		[means: closure]
	}
	
	// The DSL types are checked when the script runs: report a wrong brick as a
	// model error rather than a cast exception.
	protected Object expect(Object element, Class type, String kind, String what) {
		if (!type.isInstance(element)) {
			String name = element.respondsTo('getName') ? "'${element.getName()}'" : "'${element}'"
			throw new InvalidModelException(["${name} is not ${kind}: only ${kind} ${what}.".toString()])
		}
		element
	}

	// initial state
	def initial(state) {
		((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().setInitialState((NormalState) expect(state instanceof String ? ((GroovuinoMLBinding)this.getBinding()).getVariable(state) : state, NormalState, "a normal state", "can be the initial state"))
	}
	
	// from state1 to state2 when sensor becomes signal [(and | or) sensor becomes signal]*n
	// "and" binds tighter than "or": a and b or c and d means (a and b) or (c and d).
	def from(state1) {
		[to: { state2 -> 
			[when: { sensor ->
				def transition = ((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().createTransition(
					(NormalState) expect(state1 instanceof String ? ((GroovuinoMLBinding)this.getBinding()).getVariable(state1) : state1, NormalState, "a normal state", "has transitions"),
					(State) expect(state2 instanceof String ? ((GroovuinoMLBinding)this.getBinding()).getVariable(state2) : state2, State, "a state", "can follow a transition"))
				// the condition in disjunctive form: a list of conjunctions of sensor reads.
				// The tree is rebuilt after each read, so it is complete wherever the chain stops.
				List<List<SensorCondition>> conjunctions = [[]]
				def read
				read = { reader ->
					[becomes: { signal ->
						conjunctions.last().add(new SensorCondition(
							(Sensor) expect(reader instanceof String ? ((GroovuinoMLBinding)this.getBinding()).getVariable(reader) : reader, Sensor, "a sensor", "is read in a condition"),
							signal instanceof String ? (SIGNAL)((GroovuinoMLBinding)this.getBinding()).getVariable(signal) : (SIGNAL)signal))
						transition.setCondition(GroovuinoMLModel.disjunction(conjunctions))
						[and: read, or: { other -> conjunctions.add([]); read(other) }]
					}]
				}
				read(sensor)
			}]
		}]
	}
	
	// export name
	def export(String name) {
		println(((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().generateCode(name).toString())
	}
	
	// disable run method while running
	int count = 0
	abstract void scriptBody()
	def run() {
		if(count == 0) {
			count++
			scriptBody()
		} else {
			println "Run method is disabled"
		}
	}
}
