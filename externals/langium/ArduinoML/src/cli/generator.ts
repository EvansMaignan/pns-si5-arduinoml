import fs from 'fs';
import { CompositeGeneratorNode, NL, toString } from 'langium';
import path from 'path';
import { Action, Actuator, App, ErrorState, isActuator, isErrorLed, isErrorState, isNormalActuator, isNormalState, isSensor, Sensor, NormalState, Transition } from '../language-server/generated/ast';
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
enum STATE {`+app.states.map(s => s.name).join(', ')+`};

STATE currentState = `+app.initial.ref?.name+`;`
    ,NL);

    if (app.states.some(isErrorState)) {
        compileBlinkError(app, fileNode)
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
        }
	}


    fileNode.append(`
	}
	void loop() {
			switch(currentState){`,NL)
			for(const state of app.states){
				if (isErrorState(state)) {
					compileErrorState(state, fileNode)
				} else if (isNormalState(state)) {
					compileState(state, fileNode)
				}
            }
	fileNode.append(`
		}
	}
	`,NL);




    }

	function compileActuator(actuator: Actuator, fileNode: CompositeGeneratorNode) {
        fileNode.append(`
		pinMode(`+actuator.outputPin+`, OUTPUT); // `+actuator.name+` [`+(isErrorLed(actuator) ? 'ErrorLed' : 'Actuator')+`]`)
    }

	// Blinks the error LED `code` times, then pauses, so the code can be counted.
	function compileBlinkError(app: App, fileNode: CompositeGeneratorNode) {
		const actuators = app.bricks.filter(isNormalActuator)
		fileNode.append(`
void blinkError(int code) {`)
		for (const actuator of actuators) {
			fileNode.append(`
	digitalWrite(`+actuator.outputPin+`, LOW); // `+actuator.name+` off`)
		}
		fileNode.append(`
	for (int i = 0; i < code; i++) {
		digitalWrite(`+app.bricks.find(isErrorLed)?.outputPin+`, HIGH);
		delay(200);
		digitalWrite(`+app.bricks.find(isErrorLed)?.outputPin+`, LOW);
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
					blinkError(`+state.code+`);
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
		compileTransitions(state.transitions, fileNode)
		fileNode.append(`
				break;`)
    }
	

	function compileAction(action: Action, fileNode:CompositeGeneratorNode) {
		fileNode.append(`
					digitalWrite(`+action.actuator.ref?.outputPin+`,`+action.value.value+`);`)
	}

	function sensorsOf(transitions: Transition[]): string[] {
		const names = transitions.flatMap(t => t.conditions.map(c => c.sensor.ref?.name ?? ''))
		return names.filter((n, i) => names.indexOf(n) === i)
	}

	function compileTransitions(transitions: Transition[], fileNode:CompositeGeneratorNode) {
		for(const name of sensorsOf(transitions)){
			fileNode.append(`
		 			`+name+`BounceGuard = millis() - `+name+`LastDebounceTime > debounce;`)
		}
		transitions.forEach((transition, i) => {
			const reads = transition.conditions.map(c => 'digitalRead('+c.sensor.ref?.inputPin+') == '+c.value.value)
			const guards = sensorsOf([transition]).map(n => n+'BounceGuard')
			fileNode.append(`
					`+(i === 0 ? '' : 'else ')+`if( `+reads.concat(guards).join(' && ')+`) {`)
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
