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

// A brick plugged on one digital pin. Langium does not inherit the supertypes
// transitively when it checks the types, so the subclasses also list Brick.
interface DigitalBrick extends Brick {
	pin: number
}

interface Sensor extends DigitalBrick, Brick {}

interface Actuator extends DigitalBrick, Brick {}

// An LCD screen (16x2) plugged on a bus of the shield. The bus pins are
// reserved: no other brick can use them. Only BUS 1 (D2 to D9) is supported.
interface Screen extends Brick {
	bus: number
}

// The red LED that signals errors (exception throwing extension): in an error
// state it blinks the error code, pauses, and starts again. It is not an
// Actuator, so no action can drive it: only the error states use it.
interface ErrorLed extends DigitalBrick, Brick {}

interface State {
	name: string
}

interface NormalState extends State {
	actions: Action[]
	transitions: Transition[]
}

// Sink state: no action, no transition. Once entered, every actuator is
// switched off, the screen, if any, is cleared, and the ErrorLed blinks the
// code forever. The error is shown by the LED only.
interface ErrorState extends State {
	code: number
}

// What a state does while the sketch is in it.
interface Action {}

// Sets an actuator to HIGH or LOW.
interface WriteAction extends Action {
	actuator: @Actuator
	value: 'HIGH' | 'LOW'
}

// Writes a message on one line of the screen (line 1 when not given), made of
// constant texts and of the current value of digital bricks.
interface Print extends Action {
	screen: @Screen
	line?: number
	parts: MessagePart[]
}

interface MessagePart {}

// A constant text, written as is.
interface Text extends MessagePart {
	value: string
}

// The current value of a sensor or an actuator: HIGH or LOW.
interface BrickValue extends MessagePart {
	brick: @DigitalBrick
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
	value: 'HIGH' | 'LOW'
}

// Value of a digital pin. Langium 1.0 does not let a property declared with
// this type be assigned by a parser rule, so the properties above repeat the
// literals; the UML generator shows them as this enumeration.
type SIGNAL = 'HIGH' | 'LOW';

// Concrete syntax.

entry App returns App:
	'app' name=ID 'initial' 'state' initial=[NormalState:ID]
	'{'
		'bricks'
		(bricks+=Actuator | bricks+=Screen | bricks+=ErrorLed | bricks+=Sensor)+

		'states'
		(states+=NormalState)+

		('errors'
		(errorStates+=ErrorState)+)?
	'}';

Actuator returns Actuator:
	'Actuator' name=ID ':' pin=INT;

ErrorLed returns ErrorLed:
	'ErrorLed' name=ID ':' pin=INT;

Screen returns Screen:
	'Screen' name=ID ':' 'bus' bus=INT;

Sensor returns Sensor:
	'Sensor' name=ID ':' pin=INT;

NormalState returns NormalState:
	name=ID '{'
		(actions+=WriteAction | actions+=Print)+
		transitions+=Transition
		(transitions+=Transition)*
	'}';

ErrorState returns ErrorState:
	name=ID 'code' code=INT;

WriteAction returns WriteAction:
	actuator=[Actuator:ID] '<=' value=('HIGH' | 'LOW');

// lcd shows "door ", door1        lcd line 2 shows "LED ", led
Print returns Print:
	screen=[Screen:ID] ('line' line=INT)? 'shows'
	(parts+=Text | parts+=BrickValue) (',' (parts+=Text | parts+=BrickValue))*;

Text returns Text:
	value=STRING;

BrickValue returns BrickValue:
	brick=[DigitalBrick:ID];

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
	sensor=[Sensor:ID] 'is' value=('HIGH' | 'LOW');

hidden terminal WS: /\s+/;
terminal ID: /[_a-zA-Z][\w_]*/;
terminal INT returns number: /[0-9]+/;
terminal STRING: /"[^"]*"|'[^']*'/;

hidden terminal ML_COMMENT: /\/\*[\s\S]*?\*\//;
hidden terminal SL_COMMENT: /\/\/[^\n\r]*/;
