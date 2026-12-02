import fs from 'fs';
import { CompositeGeneratorNode, NL, toString } from 'langium';
import path from 'path';
import { Action, Actuator, App, Condition, ErrorState, isActuator, isAndCondition, isBrickValue, isErrorLed, isErrorState, isNotCondition, isOrCondition, isPrint, isScreen, isSensor, isSensorCondition, isText, isWriteAction, MessagePart, NormalState, Print, Screen, Sensor, Transition } from '../language-server/generated/ast';
import { LCD_COLUMNS, LCD_LINES, messageWidth } from '../language-server/arduino-ml-validator';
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

    const screen = app.bricks.find(isScreen)
    if (screen) {
        compileScreen(screen, fileNode)
    }
    if (app.errorStates.length > 0) {
        compileStopActuators(app, fileNode)
    }
    const errorLed = app.bricks.find(isErrorLed)
    if (errorLed) {
        compileBlinkError(errorLed.pin, fileNode)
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
		pinMode(`+brick.pin+`, OUTPUT); // `+brick.name+` [ErrorLed]`)
        }
	}
    if (screen) {
        fileNode.append(`
		`+screen.name+`.begin(16, 2); // `+screen.name+` [Screen] on BUS `+screen.bus)
    }


    fileNode.append(`
	}
	void loop() {`)
    // Each sensor is read once per tick, before the conditions are tested:
    // every condition sees the same value, even when a pin changes while they
    // are evaluated (a bouncing button read twice could give HIGH then LOW).
    // A sensor shown on the screen is read the same way.
    for(const sensor of readSensors(app)){
        fileNode.append(`
			int `+sensor.name+`Value = digitalRead(`+sensor.pin+`);`)
    }
    fileNode.append(`
			switch(currentState){`,NL)
			for(const state of app.states){
				compileState(state, screen, fileNode)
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
		pinMode(`+actuator.pin+`, OUTPUT); // `+actuator.name+` [Actuator]`)
    }

	// BUS 1 of the shield, wired as LiquidCrystal(rs, rw, enable, d4, d5, d6, d7).
	const BUS_PINS: Record<number, string> = { 1: '2, 3, 4, 5, 6, 7, 8' }

	function compileScreen(screen: Screen, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
#include <LiquidCrystal.h>
LiquidCrystal `+screen.name+`(`+BUS_PINS[screen.bus]+`); // BUS `+screen.bus+`
`,NL)
	}

	function compileStopActuators(app: App, fileNode: CompositeGeneratorNode) {
		fileNode.append(`
void stopActuators() {`)
		for (const actuator of app.bricks.filter(isActuator)) {
			fileNode.append(`
	digitalWrite(`+actuator.pin+`, LOW); // `+actuator.name+` off`)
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
		fileNode.append(`
					blinkError(`+state.code+`);`)
		fileNode.append(`
				break;`)
	}

	function compileSensor(sensor:Sensor, fileNode: CompositeGeneratorNode) {
    	fileNode.append(`
		pinMode(`+sensor.pin+`, INPUT); // `+sensor.name+` [Sensor]`)
	}

    function compileState(state: NormalState, screen: Screen | undefined, fileNode: CompositeGeneratorNode) {
        fileNode.append(`
				case `+state.name+`:`)
		for(const action of state.actions){
			compileAction(action, fileNode)
		}
		if (screen) {
			compileBlankLines(state, screen, fileNode)
		}
		compileTransitions(state.transitions, screen, fileNode)
		fileNode.append(`
				break;`)
    }
	

	function compileAction(action: Action, fileNode:CompositeGeneratorNode) {
		if (isWriteAction(action)) {
			fileNode.append(`
					digitalWrite(`+action.actuator.ref?.pin+`,`+action.value+`);`)
		} else if (isPrint(action)) {
			compilePrint(action, fileNode)
		}
	}

	// The message is rewritten on every tick, without clear(): writing the same
	// characters again does not flicker, and the brick values stay up to date.
	// Spaces fill the rest of the line, so a longer message written before
	// leaves nothing behind. A value always takes 4 columns ("HIGH" or "LOW "),
	// so the padding is known when the code is generated.
	function compilePrint(print: Print, fileNode: CompositeGeneratorNode) {
		const screen = print.screen.ref?.name
		fileNode.append(`
					`+screen+`.setCursor(0, `+(lineOf(print) - 1)+`);`)
		for (const part of print.parts) {
			fileNode.append(`
					`+screen+`.print(`+compilePart(part)+`);`)
		}
		const padding = LCD_COLUMNS - messageWidth(print)
		if (padding > 0) {
			fileNode.append(`
					`+screen+`.print("`+' '.repeat(padding)+`");`)
		}
	}

	function lineOf(print: Print): number {
		return print.line ?? 1
	}

	// A sensor is printed from its read of this tick. An actuator is read back
	// from its output pin: on an Uno, digitalRead gives the level last written.
	function compilePart(part: MessagePart): string {
		if (isText(part)) {
			return '"'+part.value.replace(/\\/g, '\\\\').replace(/"/g, '\\"')+'"'
		}
		const brick = isBrickValue(part) ? part.brick.ref : undefined
		const value = isSensor(brick) ? brick.name+'Value' : 'digitalRead('+brick?.pin+')'
		return value+' == HIGH ? "HIGH" : "LOW "'
	}

	// A line that the state does not write is blanked: it would otherwise keep
	// the message of the previous state.
	function compileBlankLines(state: NormalState, screen: Screen, fileNode: CompositeGeneratorNode) {
		const written = state.actions.filter(isPrint).map(lineOf)
		for (let line = 1; line <= LCD_LINES; line++) {
			if (!written.includes(line)) {
				fileNode.append(`
					`+screen.name+`.setCursor(0, `+(line - 1)+`);
					`+screen.name+`.print("`+' '.repeat(LCD_COLUMNS)+`");`)
			}
		}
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

	/** Sensors read by at least one transition or shown on the screen, in declaration order. */
	function readSensors(app: App): Sensor[] {
		const shown = app.states.flatMap(s => s.actions.filter(isPrint))
			.flatMap(p => p.parts.filter(isBrickValue).map(v => v.brick.ref))
		const read = sensorsOf(app.states.flatMap(s => s.transitions))
		return app.bricks.filter(isSensor).filter(s => read.includes(s.name) || shown.includes(s))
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
			return condition.sensor.ref?.name+'Value == '+condition.value
		}
		if (isNotCondition(condition)) {
			const negated = condition.operand
			if (isSensorCondition(negated)) {
				return negated.sensor.ref?.name+'Value != '+negated.value
			}
			// In C, ! binds tighter than == and !=, so its operand is always parenthesized.
			return '!('+compileCondition(negated)+')'
		}
		const level = precedence(condition)
		const operator = isOrCondition(condition) ? ' || ' : ' && '
		return operand(condition.left, level)+operator+operand(condition.right, level)
	}

	function compileTransitions(transitions: Transition[], screen: Screen | undefined, fileNode:CompositeGeneratorNode) {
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
						currentState = `+transition.next.ref?.name+`;`)
			// An error is shown by the LED only: the screen is cleared once, when
			// the error is entered, so that no message of the last state stays on it.
			if (screen && isErrorState(transition.next.ref)) {
				fileNode.append(`
						`+screen.name+`.clear();`)
			}
			fileNode.append(`
					}`)
		})
		fileNode.append(`
		`)
	}
