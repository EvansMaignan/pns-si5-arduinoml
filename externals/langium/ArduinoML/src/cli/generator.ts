import fs from 'fs';
import { CompositeGeneratorNode, NL, toString } from 'langium';
import path from 'path';
import { Action, Actuator, App, Condition, ErrorState, isActuator, isAndCondition, isErrorLed, isNotCondition, isOrCondition, isSensor, isSensorCondition, isStateActuator, Sensor, NormalState, State, StateActuator, Transition } from '../language-server/generated/ast';
import { extractDestinationAndName } from './cli-util';

export function generateInoFile(app: App, filePath: string, destination: string | undefined): string {
    const data = extractDestinationAndName(filePath, destination);
    const generatedFilePath = `${path.join(data.destination, data.name)}.ino`;

    const fileNode = new CompositeGeneratorNode();
    compile(app,fileNode)
    
    
    if (!fs.existsSync(data.destination)) {
        fs.mkdirSync(data.destination, { recursive: true });
    }
    fs.writeFileSync(generatedFilePath, toString(fileNode));
    return generatedFilePath;
}


function compile(app:App, fileNode:CompositeGeneratorNode){
    fileNode.append(
	`
//Wiring code generated from an ArduinoML model
// Application name: `+app.name+`

long debounce = 200;
enum STATE {`+[...app.states, ...app.errorStates].map(s => s.name).join(', ')+`};

STATE currentState = `+app.initial.ref?.name+`;`
    ,NL);

    const screen = app.bricks.find(isStateActuator)
    if (screen) {
        compileScreen(screen, fileNode)
    }
    if (app.errorStates.length > 0) {
        compileStopActuators(app, fileNode)
    }
    const errorLed = app.bricks.find(isErrorLed)
    if (errorLed) {
        compileBlinkError(errorLed.outputPin, fileNode)
    }
	
    for(const brick of app.bricks){
        if (isSensor(brick)){
            fileNode.append(`
bool `+brick.name+`BounceGuard = false;
long `+brick.name+`LastDebounceTime = 0;

            `,NL);
        }
    }
    fileNode.append(`
	void setup(){`);
    for(const brick of app.bricks){
        if (isSensor(brick)){
       		compileSensor(brick,fileNode);
		}else if (isActuator(brick)){
            compileActuator(brick,fileNode);
        }else if (isErrorLed(brick)){
            fileNode.append(`
		pinMode(`+brick.outputPin+`, OUTPUT); // `+brick.name+` [ErrorLed]`)
        }
	}
    if (screen) {
        fileNode.append(`
		`+screen.name+`.begin(16, 2); // `+screen.name+` [StateActuator] on BUS `+screen.bus)
    }


    fileNode.append(`
	}
	void loop() {`)
    if (screen) {
        fileNode.append(`
			bool entering = currentState != lastState;
			lastState = currentState;`)
    }
    // Each sensor is read once per tick, before the conditions are tested:
    // every condition sees the same value, even when a pin changes while they
    // are evaluated (a bouncing button read twice could give HIGH then LOW).
    for(const sensor of readSensors(app)){
        fileNode.append(`
			int `+sensor.name+`Value = digitalRead(`+sensor.inputPin+`);`)
    }
    fileNode.append(`
			switch(currentState){`,NL)
			for(const state of app.states){
				compileState(state, fileNode)
            }
			for(const state of app.errorStates){
				compileErrorState(state, fileNode)
            }
	fileNode.append(`
		}
	}
	`,NL);




    }

	function compileActuator(actuator: Actuator, fileNode: CompositeGeneratorNode) {
        fileNode.append(`
		pinMode(`+actuator.outputPin+`, OUTPUT); // `+actuator.name+` [Actuator]`)
    }

	// BUS 1 of the shield, wired as LiquidCrystal(rs, rw, enable, d4, d5, d6, d7).
	const BUS_PINS: Record<number, string> = { 1: '2, 3, 4, 5, 6, 7, 8' }

	// -1 matches no state, so the initial state counts as entered.
	function compileScreen(screen: StateActuator, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
#include <LiquidCrystal.h>
LiquidCrystal `+screen.name+`(`+BUS_PINS[screen.bus]+`); // BUS `+screen.bus+`
int lastState = -1;
`,NL)
	}

	// Written only when the state is entered: loop() comes back here every
	// tick, and clearing the screen every tick makes it flicker.
	function compileShow(state: State, text: string, fileNode: CompositeGeneratorNode) {
		const screen = state.actuator?.ref
		if (screen) {
			fileNode.append(`
					if (entering) {
						`+screen.name+`.clear();
						`+screen.name+`.print("`+text+`");
					}`)
		}
	}

	function compileStopActuators(app: App, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
void stopActuators() {`)
		for (const actuator of app.bricks.filter(isActuator)) {
			fileNode.append(`
	digitalWrite(`+actuator.outputPin+`, LOW); // `+actuator.name+` off`)
		}
		fileNode.append(`
}
`,NL)
	}

	// Exception throwing: the error LED blinks the code (3 blinks for error 3),
	// then stays off for a pause. blinkError blocks for one whole sequence:
	// an error state is a sink with nothing else to do, and loop() calls it
	// again, so the sequence repeats forever.
	function compileBlinkError(pin: number, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
void blinkError(int code) {
	for (int i = 0; i < code; i++) {
		digitalWrite(`+pin+`, HIGH);
		delay(200);
		digitalWrite(`+pin+`, LOW);
		delay(200);
	}
	delay(1000);
}
`,NL)
	}

	// No transition is generated: the sketch stays in this state forever.
	function compileErrorState(state: ErrorState, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
				case `+state.name+`:
					stopActuators();`)
		compileShow(state, 'E '+state.name, fileNode)
		fileNode.append(`
					blinkError(`+state.code+`);`)
		fileNode.append(`
				break;`)
	}

	function compileSensor(sensor:Sensor, fileNode: CompositeGeneratorNode) {
    	fileNode.append(`
		pinMode(`+sensor.inputPin+`, INPUT); // `+sensor.name+` [Sensor]`)
	}

    function compileState(state: NormalState, fileNode: CompositeGeneratorNode) {
        fileNode.append(`
				case `+state.name+`:`)
		for(const action of state.actions){
			compileAction(action, fileNode)
		}
		compileShow(state, state.name, fileNode)
		compileTransitions(state.transitions, fileNode)
		fileNode.append(`
				break;`)
    }
	

	function compileAction(action: Action, fileNode:CompositeGeneratorNode) {
		fileNode.append(`
					digitalWrite(`+action.actuator.ref?.outputPin+`,`+action.value.value+`);`)
	}

	/** Sensors read by a condition, in reading order (a sensor read twice appears twice). */
	function sensorsOfCondition(condition: Condition): string[] {
		if (isSensorCondition(condition)) {
			return [condition.sensor.ref?.name ?? '']
		}
		if (isNotCondition(condition)) {
			return sensorsOfCondition(condition.operand)
		}
		return sensorsOfCondition(condition.left).concat(sensorsOfCondition(condition.right))
	}

	/** Sensors read by at least one transition, in declaration order. */
	function readSensors(app: App): Sensor[] {
		const read = sensorsOf(app.states.flatMap(s => s.transitions))
		return app.bricks.filter(isSensor).filter(s => read.includes(s.name))
	}

	function sensorsOf(transitions: Transition[]): string[] {
		const names = transitions.flatMap(t => sensorsOfCondition(t.condition))
		return names.filter((n, i) => names.indexOf(n) === i)
	}

	/** Binding strength of each operator, from the loosest: or (||) < and (&&) < not < sensor read. */
	function precedence(condition: Condition): number {
		if (isOrCondition(condition)) return 1
		if (isAndCondition(condition)) return 2
		if (isNotCondition(condition)) return 3
		return 4
	}

	/** Compiles a condition to a C boolean expression, with parentheses only where the precedence needs them. */
	function compileCondition(condition: Condition): string {
		const operand = (child: Condition, min: number) => {
			const code = compileCondition(child)
			return precedence(child) < min ? '('+code+')' : code
		}
		if (isSensorCondition(condition)) {
			return condition.sensor.ref?.name+'Value == '+condition.value.value
		}
		if (isNotCondition(condition)) {
			const negated = condition.operand
			if (isSensorCondition(negated)) {
				return negated.sensor.ref?.name+'Value != '+negated.value.value
			}
			// In C, ! binds tighter than == and !=, so its operand is always parenthesized.
			return '!('+compileCondition(negated)+')'
		}
		const level = precedence(condition)
		const operator = isOrCondition(condition) ? ' || ' : ' && '
		return operand(condition.left, level)+operator+operand(condition.right, level)
	}

	function compileTransitions(transitions: Transition[], fileNode:CompositeGeneratorNode) {
		for(const name of sensorsOf(transitions)){
			fileNode.append(`
		 			`+name+`BounceGuard = millis() - `+name+`LastDebounceTime > debounce;`)
		}
		transitions.forEach((transition, i) => {
			// The transition fires only when its condition holds and none of the sensors it reads has bounced recently.
			const condition = transition.condition
			const guards = sensorsOf([transition]).map(n => n+'BounceGuard')
			const test = guards.length > 0 && precedence(condition) < 2 ? '('+compileCondition(condition)+')' : compileCondition(condition)
			fileNode.append(`
					`+(i === 0 ? '' : 'else ')+`if( `+[test].concat(guards).join(' && ')+`) {`)
			for(const name of sensorsOf([transition])){
				fileNode.append(`
						`+name+`LastDebounceTime = millis();`)
			}
			fileNode.append(`
						currentState = `+transition.next.ref?.name+`;
					}`)
		})
		fileNode.append(`
		`)
	}
