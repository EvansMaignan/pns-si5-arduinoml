grammar ArduinoMl

// Abstract syntax: the metamodel, declared explicitly. Common fields live on
// the abstract classes. The parser rules below only give the concrete syntax.

// Normal side (bricks, states) and error side (errorActuators, errorStates)
// are separate collections.
interface App {
	name: string
	initial: @NormalState
	bricks: Brick[]
	states: NormalState[]
	errorActuators: ErrorActuator[]
	errorStates: ErrorState[]
}

interface Brick {
	name: string
}

interface Sensor extends Brick {
	inputPin: number
}

// Any digital output. Only a NormalActuator can be driven by an action.
interface Actuator extends Brick {
	outputPin: number
}

// "Brick" is repeated because Langium 1.0 only accepts direct subtypes of
// Brick in App.bricks. It changes nothing, Actuator already extends Brick.
interface NormalActuator extends Actuator, Brick {}

// Output that signals error codes (a LED, an active buzzer...). Its pin is
// reserved: no other brick can use it. Actions reference NormalActuators
// only, so no action can drive it.
interface ErrorActuator extends Actuator {}

interface State {
	name: string
}

interface NormalState extends State {
	actions: Action[]
	transitions: Transition[]
}

// Sink state: no action, no transition. Once entered, every actuator is
// switched off and its error actuator signals the code forever.
interface ErrorState extends State {
	code: number
	actuator: @ErrorActuator
}

interface Action {
	actuator: @NormalActuator
	value: Signal
}

interface Transition {
	conditions: Condition[]
	next: @State
}

interface Condition {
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
		(bricks+=NormalActuator | bricks+=Sensor)+

		'states'
		(states+=NormalState)+

		('errors'
		(errorActuators+=ErrorActuator)+
		(errorStates+=ErrorState)+)?
	'}';

NormalActuator returns NormalActuator:
	'Actuator' name=ID ':' outputPin=INT;

ErrorActuator returns ErrorActuator:
	'ErrorActuator' name=ID ':' outputPin=INT;

Sensor returns Sensor:
	'Sensor' name=ID ':' inputPin=INT;

NormalState returns NormalState:
	name=ID '{'
		actions+=Action
		(actions+=Action)*
		transitions+=Transition
		(transitions+=Transition)*
	'}';

ErrorState returns ErrorState:
	name=ID 'code' code=INT 'via' actuator=[ErrorActuator:ID];

Action returns Action:
	actuator=[NormalActuator:ID] '<=' value=Signal;

Transition returns Transition:
	conditions+=Condition ('and' conditions+=Condition)* '=>' next=[State:ID];

Condition returns Condition:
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
