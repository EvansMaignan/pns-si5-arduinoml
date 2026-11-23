grammar ArduinoMl

entry App:
	'app' name=ID 'initial' 'state' initial=[State:ID]
	'{'
		'bricks'
		bricks+=Brick
		(bricks+=Brick)* 
		
		'states'
		states+=AnyState
		( states+=AnyState)* 		
	'}';

Brick :
	(Actuator | Sensor | ErrorLed);

Actuator:
	{infer Actuator}
	'Actuator' name=ID ':' outputPin=INT;

Sensor :
	{infer Sensor}
	'Sensor'  name=ID ':' inputPin=INT;

// LED that signals the error states. It is not an Actuator, so no
// action of a normal state can drive it.
ErrorLed:
	'ErrorLed' name=ID ':' outputPin=INT;

AnyState:
	(State | ErrorState);

// Sink state: no action, no transition. Once entered, every actuator is
// switched off and the error LED blinks the code forever.
ErrorState:
	'error' name=ID 'code' code=INT;
	
State :
	name=ID '{'
		actions+=Action
		(actions+=Action)* 
		transitions+=Transition
		(transitions+=Transition)*
	'}';


Action :
	actuator=[Actuator:ID] '<=' value=Signal;

Transition :
	conditions+=Condition ('and' conditions+=Condition)* '=>' next=[AnyState:ID];

Condition :
	sensor=[Sensor:ID] 'is' value=Signal;

Signal:
    value=(HIGH | LOW);
terminal HIGH : 'HIGH';
terminal LOW : 'LOW';

hidden terminal WS: /\s+/;
terminal ID: /[_a-zA-Z][\w_]*/;
terminal INT returns number: /[0-9]+/;
terminal STRING: /"[^"]*"|'[^']*'/;

hidden terminal ML_COMMENT: /\/\*[\s\S]*?\*\//;
hidden terminal SL_COMMENT: /\/\/[^\n\r]*/;
