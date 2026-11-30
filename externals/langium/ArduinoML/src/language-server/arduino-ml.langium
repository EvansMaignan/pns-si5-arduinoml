grammar ArduinoMl

// Abstract syntax: the metamodel, declared explicitly. Common fields live on
// the abstract classes. The parser rules below only give the concrete syntax.

// Normal states and error states are separate collections.
interface App {
	name: string
	initial: @NormalState
	bricks: Brick[]
	states: NormalState[]
	errorStates: ErrorState[]
}

interface Brick {
	name: string
}

interface Sensor extends Brick {
	inputPin: number
}

interface Actuator extends Brick {
	outputPin: number
}

// Shows the status of the system: an LCD screen (16x2) plugged on a bus of
// the shield. It shows the name of the current state, with "E " in front of
// an error state. The bus pins are reserved: no other brick can use them.
// Only BUS 1 (D2 to D9) is supported.
interface StateActuator extends Brick {
	bus: number
}

// The red LED that signals errors (exception throwing extension): in an error
// state it blinks the error code, pauses, and starts again. It is not an
// Actuator, so no action can drive it: only the error states use it.
interface ErrorLed extends Brick {
	outputPin: number
}

// actuator: the StateActuator that shows this state (optional).
interface State {
	name: string
	actuator?: @StateActuator
}

interface NormalState extends State {
	actions: Action[]
	transitions: Transition[]
}

// Sink state: no action, no transition. Once entered, every actuator is
// switched off, the ErrorLed blinks the code forever, and the StateActuator,
// if any, shows the error.
interface ErrorState extends State {
	code: number
}

interface Action {
	actuator: @Actuator
	value: Signal
}

interface Transition {
	condition: Condition
	next: @State
}

// Boolean condition of a transition: a tree of or / and / not over sensor reads.
type Condition = OrCondition | AndCondition | NotCondition | SensorCondition;

interface OrCondition {
	left: Condition
	right: Condition
}

interface AndCondition {
	left: Condition
	right: Condition
}

interface NotCondition {
	operand: Condition
}

interface SensorCondition {
	sensor: @Sensor
	value: Signal
}

interface Signal {
	value: string
}

// Concrete syntax.

entry App returns App:
	'app' name=ID 'initial' 'state' initial=[NormalState:ID]
	'{'
		'bricks'
		(bricks+=Actuator | bricks+=StateActuator | bricks+=ErrorLed | bricks+=Sensor)+

		'states'
		(states+=NormalState)+

		('errors'
		(errorStates+=ErrorState)+)?
	'}';

Actuator returns Actuator:
	'Actuator' name=ID ':' outputPin=INT;

ErrorLed returns ErrorLed:
	'ErrorLed' name=ID ':' outputPin=INT;

StateActuator returns StateActuator:
	'StateActuator' name=ID ':' 'bus' bus=INT;

Sensor returns Sensor:
	'Sensor' name=ID ':' inputPin=INT;

NormalState returns NormalState:
	name=ID ('via' actuator=[StateActuator:ID])? '{'
		actions+=Action
		(actions+=Action)*
		transitions+=Transition
		(transitions+=Transition)*
	'}';

ErrorState returns ErrorState:
	name=ID 'code' code=INT ('via' actuator=[StateActuator:ID])?;

Action returns Action:
	actuator=[Actuator:ID] '<=' value=Signal;

Transition returns Transition:
	condition=Condition '=>' next=[State:ID];

// From the loosest to the tightest binding: or < and < not.
// Parentheses override the precedence: not (button1 is HIGH or button2 is HIGH)
Condition returns Condition:
	Disjunction;

Disjunction returns Condition:
	Conjunction ({OrCondition.left=current} 'or' right=Conjunction)*;

Conjunction returns Condition:
	Negation ({AndCondition.left=current} 'and' right=Negation)*;

Negation returns Condition:
	{NotCondition} 'not' operand=Negation | Atom;

Atom returns Condition:
	'(' Condition ')' | SensorCondition;

SensorCondition returns SensorCondition:
	sensor=[Sensor:ID] 'is' value=Signal;

Signal returns Signal:
	value=(HIGH | LOW);

terminal HIGH : 'HIGH';
terminal LOW : 'LOW';

hidden terminal WS: /\s+/;
terminal ID: /[_a-zA-Z][\w_]*/;
terminal INT returns number: /[0-9]+/;
terminal STRING: /"[^"]*"|'[^']*'/;

hidden terminal ML_COMMENT: /\/\*[\s\S]*?\*\//;
hidden terminal SL_COMMENT: /\/\/[^\n\r]*/;
