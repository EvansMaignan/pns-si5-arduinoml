import { ValidationAcceptor, ValidationChecks } from 'langium';
import { ArduinoMlAstType, App, Brick, Condition, isAndCondition, isBrickValue, isDigitalBrick, isErrorLed, isNotCondition, isOrCondition, isPrint, isScreen, isSensor, isSensorCondition, isText, isWriteAction, NormalState, Print } from './generated/ast';
import type { ArduinoMlServices } from './arduino-ml-module';

// Size of the LCD screen.
export const LCD_COLUMNS = 16;
export const LCD_LINES = 2;

// A brick value is printed as "HIGH" or "LOW " (padded): always 4 columns.
export const VALUE_WIDTH = 4;

/** Number of columns a message takes on the screen. */
export function messageWidth(print: Print): number {
    return print.parts.reduce((width, part) => width + (isText(part) ? part.value.length : VALUE_WIDTH), 0);
}

// Names the sketch already uses: an element with one of them would not compile.
// Same list as GroovuinoMLModel.RESERVED.
export const RESERVED = new Set([
    'setup', 'loop', 'debounce', 'currentState', 'STATE', 'stopActuators', 'blinkError',
    'HIGH', 'LOW', 'INPUT', 'OUTPUT', 'boolean', 'byte', 'word', 'String', 'LiquidCrystal',
    'millis', 'delay', 'digitalRead', 'digitalWrite', 'pinMode',
    'auto', 'bool', 'break', 'case', 'char', 'class', 'const', 'continue', 'default', 'delete', 'do',
    'double', 'else', 'enum', 'extern', 'false', 'float', 'for', 'goto', 'if', 'inline', 'int', 'long',
    'new', 'operator', 'private', 'protected', 'public', 'register', 'return', 'short', 'signed',
    'sizeof', 'static', 'struct', 'switch', 'template', 'this', 'throw', 'true', 'try', 'typedef',
    'union', 'unsigned', 'virtual', 'void', 'volatile', 'while'
]);

// Variables the sketch declares for each sensor.
export const SENSOR_SUFFIXES = ['Value', 'BounceGuard', 'LastDebounceTime'];

// Beyond this, the blinks of an error code are hard to count by eye.
const MAX_BLINKS = 9;

// Pins taken by each bus of the shield (the whole bus, from its datasheet).
const BUS_PINS: Record<number, number[]> = { 1: [2, 3, 4, 5, 6, 7, 8, 9] };

/** Value of each sensor in one row of a truth table, by sensor name. */
type Inputs = Map<string, boolean>;

/** Names of the sensors a condition reads, each once. Undefined if a sensor reference is not resolved. */
function sensorsOf(condition: Condition): string[] | undefined {
    if (isSensorCondition(condition)) {
        const name = condition.sensor.ref?.name;
        return name === undefined ? undefined : [name];
    }
    if (isNotCondition(condition)) {
        return sensorsOf(condition.operand);
    }
    const left = sensorsOf(condition.left);
    const right = sensorsOf(condition.right);
    return left && right ? [...new Set([...left, ...right])] : undefined;
}

/** Value of a condition for one row of the truth table (true = HIGH). */
function evaluate(condition: Condition, inputs: Inputs): boolean {
    if (isSensorCondition(condition)) {
        return inputs.get(condition.sensor.ref!.name) === (condition.value === 'HIGH');
    }
    if (isNotCondition(condition)) {
        return !evaluate(condition.operand, inputs);
    }
    if (isOrCondition(condition)) {
        return evaluate(condition.left, inputs) || evaluate(condition.right, inputs);
    }
    return isAndCondition(condition) && evaluate(condition.left, inputs) && evaluate(condition.right, inputs);
}

/** Every row of the truth table of the given sensors: 2^n rows, each sensor HIGH or LOW. */
function* truthTable(sensors: string[]): Generator<Inputs> {
    for (let row = 0; row < 2 ** sensors.length; row++) {
        yield new Map(sensors.map((name, i) => [name, (row >> i & 1) === 1]));
    }
}

/**
 * Register custom validation checks.
 */
export function registerValidationChecks(services: ArduinoMlServices) {
    const registry = services.validation.ValidationRegistry;
    const validator = services.validation.ArduinoMlValidator;
    const checks: ValidationChecks<ArduinoMlAstType> = {
        App: [validator.checkNothing, validator.checkNames, validator.checkScreens, validator.checkPins, validator.checkErrorStates, validator.checkErrorLed],
        NormalState: [validator.checkConditions, validator.checkActions],
        Print: validator.checkPrint
    };
    registry.register(checks, validator);
}

/**
 * Implementation of custom validations.
 */
export class ArduinoMlValidator {

    checkNothing(app: App, accept: ValidationAcceptor): void {
        if (app.name) {
            const firstChar = app.name.substring(0, 1);
            if (firstChar.toUpperCase() !== firstChar) {
                accept('warning', 'App name should start with a capital.', { node: app, property: 'name' });
            }
        }
    }

    // Bricks, states and errors share one namespace in the sketch (variables and
    // enum values): each name is used once, and not one the sketch already uses.
    checkNames(app: App, accept: ValidationAcceptor): void {
        const generated = new Set(app.bricks.filter(isSensor).flatMap(s => SENSOR_SUFFIXES.map(suffix => s.name + suffix)));
        const seen = new Set<string>();
        for (const element of [...app.bricks, ...app.states, ...app.errorStates]) {
            if (seen.has(element.name)) {
                accept('error', `'${element.name}' is already used: each name can be declared once.`, { node: element, property: 'name' });
            } else if (RESERVED.has(element.name) || generated.has(element.name)) {
                accept('error', `'${element.name}' is reserved: the generated sketch already uses this name.`, { node: element, property: 'name' });
            }
            seen.add(element.name);
        }
    }

    // One screen at most, on a supported bus, and written by some state.
    checkScreens(app: App, accept: ValidationAcceptor): void {
        const screens = app.bricks.filter(isScreen);
        for (const screen of screens.slice(1)) {
            accept('error', 'Only one screen can be declared.', { node: screen, property: 'name' });
        }
        for (const screen of screens) {
            if (!(screen.bus in BUS_PINS)) {
                accept('error', `Only BUS ${Object.keys(BUS_PINS).join(', ')} is supported.`, { node: screen, property: 'bus' });
            }
            if (!app.states.some(state => state.actions.some(action => isPrint(action) && action.screen.ref === screen))) {
                accept('warning', `Screen '${screen.name}' is written by no state: it stays blank.`, { node: screen, property: 'name' });
            }
        }
    }

    // A message must fit on its line, and only show the value of a sensor or
    // an actuator: the ErrorLed is only lit in an error state, where the
    // screen is blank, so in a message it would always read LOW.
    checkPrint(print: Print, accept: ValidationAcceptor): void {
        if (print.line !== undefined && (print.line < 1 || print.line > LCD_LINES)) {
            accept('error', `The screen has lines 1 to ${LCD_LINES}.`, { node: print, property: 'line' });
        }
        const width = messageWidth(print);
        if (width > LCD_COLUMNS) {
            accept('error', `This message takes ${width} columns, the screen has ${LCD_COLUMNS} (each brick value takes ${VALUE_WIDTH}).`, { node: print, property: 'parts' });
        }
        for (const part of print.parts) {
            // The LCD only has ASCII glyphs, and an accent takes 2 bytes in the sketch.
            if (isText(part) && !/^[\x20-\x7E]*$/.test(part.value)) {
                accept('error', 'A message can only use printable ASCII characters (no accent): the screen cannot show the others.', { node: part, property: 'value' });
            }
            if (isBrickValue(part) && isErrorLed(part.brick.ref)) {
                accept('error', `'${part.brick.ref.name}' is the error LED: only a sensor or an actuator can be shown.`, { node: part, property: 'brick' });
            }
        }
    }

    // Within one state, each actuator gets one value and each line of the
    // screen one message: a second one would overwrite the first on every tick.
    checkActions(state: NormalState, accept: ValidationAcceptor): void {
        const targets = new Set<string>();
        for (const action of state.actions) {
            const target = isWriteAction(action) ? action.actuator.ref?.name
                : isPrint(action) ? `${action.screen.ref?.name} line ${action.line ?? 1}` : undefined;
            if (target === undefined) {
                continue;
            }
            if (targets.has(target)) {
                accept('error', isWriteAction(action)
                    ? `'${target}' is already set in this state.`
                    : `'${target}' is already written in this state.`, { node: action });
            }
            targets.add(target);
        }
    }

    // A pin is used by one brick only. The screen comes first, so the error
    // lands on the other brick: the pins of its bus are reserved.
    checkPins(app: App, accept: ValidationAcceptor): void {
        const owners = new Map<number, Brick>();
        for (const screen of app.bricks.filter(isScreen)) {
            for (const pin of BUS_PINS[screen.bus] ?? []) {
                owners.set(pin, screen);
            }
        }
        for (const brick of app.bricks.filter(isDigitalBrick)) {
            const pin = brick.pin;
            // The Uno has 20 digital pins (A0 to A5 are 14 to 19); 0 and 1 are also the serial port used by the upload.
            if (pin > 19) {
                accept('error', `Pin ${pin} does not exist: the digital pins of the Arduino Uno are 0 to 19, A0 to A5 being 14 to 19.`, { node: brick, property: 'pin' });
                continue;
            }
            if (pin <= 1) {
                accept('warning', `Pin ${pin} is the serial ${pin === 0 ? 'RX' : 'TX'} line: it is shared with the USB upload.`, { node: brick, property: 'pin' });
            }
            const owner = owners.get(pin);
            if (!owner) {
                owners.set(pin, brick);
                continue;
            }
            const message = isScreen(owner)
                ? `Pin ${pin} is reserved by the screen '${owner.name}' (BUS ${owner.bus}).`
                : `Pin ${pin} is already used by '${owner.name}'.`;
            accept('error', message, { node: brick, property: 'pin' });
        }
    }

    // Checks the error side of the model: every error state needs a valid,
    // unique code and a transition that leads to it.
    checkErrorStates(app: App, accept: ValidationAcceptor): void {
        // Every state some transition leads to. Error states have no
        // transition, so only normal states can lead to an error state.
        const targets = new Set(app.states.flatMap(s => s.transitions.map(t => t.next?.ref)));
        // Codes already taken, to report each duplicate once, on the later state.
        const seen = new Set<number>();
        for (const state of app.errorStates) {
            // The code identifies the error, so it must be positive and unique.
            if (state.code < 1) {
                accept('error', 'An error code must be at least 1.', { node: state, property: 'code' });
            } else if (seen.has(state.code)) {
                accept('error', `Error code ${state.code} is already used by another error state.`, { node: state, property: 'code' });
            }
            seen.add(state.code);
            // Error states cannot be the initial state (App.initial is a
            // NormalState), so with no transition to it, it is dead code.
            if (!targets.has(state)) {
                accept('warning', `Error state '${state.name}' is never reached.`, { node: state, property: 'name' });
            }
        }
    }

    // Checks the conditions of the transitions of a state with their truth
    // table: sensors are HIGH or LOW, so trying every combination of the
    // sensors a condition reads decides exactly whether it can be true.
    // A model has at most a few sensors, so the 2^n rows stay cheap.
    checkConditions(state: NormalState, accept: ValidationAcceptor): void {
        const checked = state.transitions.flatMap(transition => {
            const sensors = transition.condition && sensorsOf(transition.condition);
            return sensors ? [{ transition, sensors }] : [];
        });
        // Each condition alone: never true is a dead transition (error),
        // always true fires on every tick once the debounce delay is over.
        const live = checked.filter(({ transition, sensors }) => {
            const rows = [...truthTable(sensors)].map(inputs => evaluate(transition.condition, inputs));
            if (!rows.includes(true)) {
                accept('error', 'This condition can never be true: the transition never fires.', { node: transition, property: 'condition' });
                return false;
            }
            if (!rows.includes(false)) {
                accept('warning', 'This condition is always true: the transition fires as soon as the state is entered (once the debounce delay is over).', { node: transition, property: 'condition' });
            }
            return true;
        });
        // Each pair: the generated code tests the transitions in the order
        // they are written (if / else if), so the first true one wins. Two
        // transitions to the same state lead to the same place whichever
        // wins (e.g. "b1 is LOW => off" and "b2 is LOW => off"): no warning.
        live.forEach((later, j) => {
            for (const earlier of live.slice(0, j)) {
                if (earlier.transition.next?.ref === later.transition.next?.ref) {
                    continue;
                }
                const rows = [...truthTable([...new Set([...earlier.sensors, ...later.sensors])])];
                const both = rows.filter(inputs => evaluate(earlier.transition.condition, inputs) && evaluate(later.transition.condition, inputs));
                if (both.length === 0) {
                    continue;
                }
                const line = (earlier.transition.$cstNode?.range.start.line ?? 0) + 1;
                const shadowed = rows.every(inputs => !evaluate(later.transition.condition, inputs) || evaluate(earlier.transition.condition, inputs));
                accept('warning', shadowed
                    ? `This transition never fires: whenever its condition is true, so is the one of line ${line}, written before it, which wins.`
                    : `This condition can be true at the same time as the one of line ${line}: the first one written wins.`,
                    { node: later.transition, property: 'condition' });
                break;
            }
        });
    }

    // Exception throwing: an error is signaled by the ErrorLed blinking its
    // code, so a model with error states needs exactly one ErrorLed, and the
    // code must stay countable by eye.
    checkErrorLed(app: App, accept: ValidationAcceptor): void {
        const errorLeds = app.bricks.filter(isErrorLed);
        for (const errorLed of errorLeds.slice(1)) {
            accept('error', 'Only one error LED can be declared.', { node: errorLed, property: 'name' });
        }
        if (app.errorStates.length > 0 && errorLeds.length === 0) {
            accept('error', 'Error states need an ErrorLed brick to blink their code.', { node: app.errorStates[0], property: 'name' });
        }
        if (app.errorStates.length === 0) {
            for (const errorLed of errorLeds) {
                accept('warning', `Error LED '${errorLed.name}' is used by no error state.`, { node: errorLed, property: 'name' });
            }
        }
        for (const state of app.errorStates.filter(s => s.code > MAX_BLINKS)) {
            accept('warning', `Code ${state.code} means ${state.code} blinks in a row: hard to count, keep codes up to ${MAX_BLINKS}.`, { node: state, property: 'code' });
        }
    }

}
