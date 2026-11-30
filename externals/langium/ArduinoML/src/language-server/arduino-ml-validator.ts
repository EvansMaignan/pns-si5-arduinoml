import { ValidationAcceptor, ValidationChecks } from 'langium';
import { ArduinoMlAstType, App, Brick, isActuator, isStateActuator, isSensor } from './generated/ast';
import type { ArduinoMlServices } from './arduino-ml-module';

const LCD_COLUMNS = 16;

// Pins taken by each bus of the shield (the whole bus, from its datasheet).
const BUS_PINS: Record<number, number[]> = { 1: [2, 3, 4, 5, 6, 7, 8, 9] };

/**
 * Register custom validation checks.
 */
export function registerValidationChecks(services: ArduinoMlServices) {
    const registry = services.validation.ValidationRegistry;
    const validator = services.validation.ArduinoMlValidator;
    const checks: ValidationChecks<ArduinoMlAstType> = {
        App: [validator.checkNothing, validator.checkStateActuators, validator.checkPins, validator.checkErrorStates]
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

    // One StateActuator at most, on a supported bus, and every state it shows
    // must fit on its 16 columns ("E " in front of an error state).
    checkStateActuators(app: App, accept: ValidationAcceptor): void {
        const stateActuators = app.bricks.filter(isStateActuator);
        for (const stateActuator of stateActuators.slice(1)) {
            accept('error', 'Only one state actuator can be declared.', { node: stateActuator, property: 'name' });
        }
        for (const stateActuator of stateActuators) {
            if (!(stateActuator.bus in BUS_PINS)) {
                accept('error', `Only BUS ${Object.keys(BUS_PINS).join(', ')} is supported.`, { node: stateActuator, property: 'bus' });
            }
        }
        for (const state of app.states.filter(s => s.actuator)) {
            if (state.name.length > LCD_COLUMNS) {
                accept('error', `'${state.name}' does not fit on the screen (${LCD_COLUMNS} characters max).`, { node: state, property: 'name' });
            }
        }
        for (const state of app.errorStates) {
            if (2 + state.name.length > LCD_COLUMNS) {
                accept('error', `'E ${state.name}' does not fit on the screen (${LCD_COLUMNS} characters max).`, { node: state, property: 'name' });
            }
        }
    }

    // A pin is used by one brick only. The StateActuator comes first, so the
    // error lands on the other brick: the pins of its bus are reserved.
    checkPins(app: App, accept: ValidationAcceptor): void {
        const owners = new Map<number, Brick>();
        for (const stateActuator of app.bricks.filter(isStateActuator)) {
            for (const pin of BUS_PINS[stateActuator.bus] ?? []) {
                owners.set(pin, stateActuator);
            }
        }
        for (const brick of app.bricks.filter(b => !isStateActuator(b))) {
            const pin = isSensor(brick) ? brick.inputPin : isActuator(brick) ? brick.outputPin : undefined;
            if (pin === undefined) {
                continue;
            }
            const owner = owners.get(pin);
            if (!owner) {
                owners.set(pin, brick);
                continue;
            }
            const message = isStateActuator(owner)
                ? `Pin ${pin} is reserved by the state actuator '${owner.name}' (BUS ${owner.bus}).`
                : `Pin ${pin} is already used by '${owner.name}'.`;
            if (isSensor(brick)) {
                accept('error', message, { node: brick, property: 'inputPin' });
            } else if (isActuator(brick)) {
                accept('error', message, { node: brick, property: 'outputPin' });
            }
        }
    }

    // Checks the error side of the model: the StateActuator must show at
    // least one state, and every error state needs a valid, unique code and a
    // transition that leads to it.
    checkErrorStates(app: App, accept: ValidationAcceptor): void {
        // A StateActuator that no state links to (via) never shows anything.
        for (const stateActuator of app.bricks.filter(isStateActuator)) {
            if (![...app.states, ...app.errorStates].some(state => state.actuator?.ref === stateActuator)) {
                accept('warning', `State actuator '${stateActuator.name}' is used by no state.`, { node: stateActuator, property: 'name' });
            }
        }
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

}
