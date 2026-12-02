package main.groovy.groovuinoml.dsl

import io.github.mosser.arduinoml.kernel.behavioral.Action
import io.github.mosser.arduinoml.kernel.behavioral.NormalState
import io.github.mosser.arduinoml.kernel.behavioral.SensorCondition
import io.github.mosser.arduinoml.kernel.behavioral.State
import io.github.mosser.arduinoml.kernel.behavioral.WriteAction
import io.github.mosser.arduinoml.kernel.structural.Actuator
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

	// state "name" means actuator becomes signal [and actuator becomes signal]*n
	def state(String name) {
		List<Action> actions = new ArrayList<Action>()
		((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().createState(name, actions)
		// recursive closure to allow multiple and statements
		def closure
		closure = { actuator -> 
			[becomes: { signal ->
				WriteAction action = new WriteAction()
				action.setActuator(actuator instanceof String ? (Actuator)((GroovuinoMLBinding)this.getBinding()).getVariable(actuator) : (Actuator)actuator)
				action.setValue(signal instanceof String ? (SIGNAL)((GroovuinoMLBinding)this.getBinding()).getVariable(signal) : (SIGNAL)signal)
				actions.add(action)
				[and: closure]
			}]
		}
		[means: closure]
	}
	
	// initial state
	def initial(state) {
		((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().setInitialState(state instanceof String ? (NormalState)((GroovuinoMLBinding)this.getBinding()).getVariable(state) : (NormalState)state)
	}
	
	// from state1 to state2 when sensor becomes signal [(and | or) sensor becomes signal]*n
	// "and" binds tighter than "or": a and b or c and d means (a and b) or (c and d).
	def from(state1) {
		[to: { state2 -> 
			[when: { sensor ->
				def transition = ((GroovuinoMLBinding) this.getBinding()).getGroovuinoMLModel().createTransition(
					state1 instanceof String ? (NormalState)((GroovuinoMLBinding)this.getBinding()).getVariable(state1) : (NormalState)state1, 
					state2 instanceof String ? (State)((GroovuinoMLBinding)this.getBinding()).getVariable(state2) : (State)state2)
				// the condition in disjunctive form: a list of conjunctions of sensor reads.
				// The tree is rebuilt after each read, so it is complete wherever the chain stops.
				List<List<SensorCondition>> conjunctions = [[]]
				def read
				read = { reader ->
					[becomes: { signal ->
						conjunctions.last().add(new SensorCondition(
							reader instanceof String ? (Sensor)((GroovuinoMLBinding)this.getBinding()).getVariable(reader) : (Sensor)reader,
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
