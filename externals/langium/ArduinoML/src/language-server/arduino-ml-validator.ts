import { ValidationAcceptor, ValidationChecks } from 'langium';
import { ArduinoMlAstType, App, Brick, isActuator, isSensor, isStateActuator, State } from './generated/ast';
import type { ArduinoMlServices } from './arduino-ml-module';

/**
 * Register custom validation checks.
 */
export function registerValidationChecks(services: ArduinoMlServices) {
    const registry = services.validation.ValidationRegistry;
    const validator = services.validation.ArduinoMlValidator;
    const checks: ValidationChecks<ArduinoMlAstType> = {
        App: [validator.checkNothing, validator.checkPins, validator.checkStateActuators, validator.checkErrorStates]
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

    // A pin is used by one brick only. StateActuators come first, so the error
    // lands on the other brick: their pin is reserved.
    checkPins(app: App, accept: ValidationAcceptor): void {
        const reserved: Brick[] = app.bricks.filter(isStateActuator);
        const owners = new Map<number, Brick>();
        for (const brick of [...reserved, ...app.bricks.filter(b => !isStateActuator(b))]) {
            const pin = isSensor(brick) ? brick.inputPin : isActuator(brick) ? brick.outputPin : undefined;
            if (pin === undefined) {
                continue;
            }
            const owner = owners.get(pin);
            if (!owner) {
                owners.set(pin, brick);
                continue;
            }
            const message = reserved.includes(owner)
                ? `Pin ${pin} is reserved for the state actuator '${owner.name}'.`
                : `Pin ${pin} is already used by '${owner.name}'.`;
            if (isSensor(brick)) {
                accept('error', message, { node: brick, property: 'inputPin' });
            } else if (isActuator(brick)) {
                accept('error', message, { node: brick, property: 'outputPin' });
            }
        }
    }

    // A StateActuator nobody points to never shows anything.
    checkStateActuators(app: App, accept: ValidationAcceptor): void {
        const states: State[] = [...app.states, ...app.errorStates];
        for (const stateActuator of app.bricks.filter(isStateActuator)) {
            if (!states.some(state => state.actuator?.ref === stateActuator)) {
                accept('warning', `State actuator '${stateActuator.name}' is used by no state.`, { node: stateActuator, property: 'name' });
            }
        }
    }

    checkErrorStates(app: App, accept: ValidationAcceptor): void {
        const targets = new Set(app.states.flatMap(s => s.transitions.map(t => t.next?.ref)));
        const seen = new Set<number>();
        for (const state of app.errorStates) {
            if (state.code < 1) {
                accept('error', 'An error code must be at least 1 (it is the number of signals).', { node: state, property: 'code' });
            } else if (seen.has(state.code)) {
                accept('error', `Error code ${state.code} is already used by another error state.`, { node: state, property: 'code' });
            }
            seen.add(state.code);
            if (!targets.has(state)) {
                accept('warning', `Error state '${state.name}' is never reached.`, { node: state, property: 'name' });
            }
        }
    }

}
