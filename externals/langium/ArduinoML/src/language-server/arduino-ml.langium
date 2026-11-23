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

// Any digital output. Only a NormalActuator can be driven by an action.
interface Actuator extends Brick {
	outputPin: number
}

// "Brick" is repeated because Langium 1.0 only accepts direct subtypes of
// Brick in App.bricks. It changes nothing, Actuator already extends Brick.
interface NormalActuator extends Actuator, Brick {}

// Tells the user the status of the system on one pin (a LED, an active
// buzzer...): off in an idle state, on in a busy state, blinking the code in
// an error state. Its pin is reserved: no other brick can use it. Actions
// reference NormalActuators only, so no action can drive it.
interface StateActuator extends Actuator, Brick {}

// actuator: the StateActuator that shows this state (optional for a normal
// state, required for an error state).
interface State {
	name: string
	actuator?: @StateActuator
}

interface NormalState extends State {
	status?: 'idle' | 'busy'
	actions: Action[]
	transitions: Transition[]
}

// Sink state: no action, no transition. Once entered, every normal actuator
// is switched off and its StateActuator blinks the code forever.
interface ErrorState extends State {
	code: number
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
		(bricks+=NormalActuator | bricks+=StateActuator | bricks+=Sensor)+

		'states'
		(states+=NormalState)+

		('errors'
		(errorStates+=ErrorState)+)?
	'}';

NormalActuator returns NormalActuator:
	'Actuator' name=ID ':' outputPin=INT;

StateActuator returns StateActuator:
	'StateActuator' name=ID ':' outputPin=INT;

Sensor returns Sensor:
	'Sensor' name=ID ':' inputPin=INT;

NormalState returns NormalState:
	name=ID (status=('idle' | 'busy') 'via' actuator=[StateActuator:ID])? '{'
		actions+=Action
		(actions+=Action)*
		transitions+=Transition
		(transitions+=Transition)*
	'}';

ErrorState returns ErrorState:
	name=ID 'code' code=INT 'via' actuator=[StateActuator:ID];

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
