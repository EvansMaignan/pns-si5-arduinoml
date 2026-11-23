import { ValidationAcceptor, ValidationChecks } from 'langium';
import { ArduinoMlAstType, App, isActuator, isSensor } from './generated/ast';
import type { ArduinoMlServices } from './arduino-ml-module';

/**
 * Register custom validation checks.
 */
export function registerValidationChecks(services: ArduinoMlServices) {
    const registry = services.validation.ValidationRegistry;
    const validator = services.validation.ArduinoMlValidator;
    const checks: ValidationChecks<ArduinoMlAstType> = {
        App: [validator.checkNothing, validator.checkErrorStates]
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

    checkErrorStates(app: App, accept: ValidationAcceptor): void {
        // The pin of an error actuator is reserved for it.
        app.errorActuators.forEach((errorActuator, i) => {
            const reserved = `Pin ${errorActuator.outputPin} is reserved for the error actuator '${errorActuator.name}'.`;
            for (const brick of app.bricks) {
                if (isSensor(brick) && brick.inputPin === errorActuator.outputPin) {
                    accept('error', reserved, { node: brick, property: 'inputPin' });
                } else if (isActuator(brick) && brick.outputPin === errorActuator.outputPin) {
                    accept('error', reserved, { node: brick, property: 'outputPin' });
                }
            }
            for (const other of app.errorActuators.slice(i + 1)) {
                if (other.outputPin === errorActuator.outputPin) {
                    accept('error', reserved, { node: other, property: 'outputPin' });
                }
            }
            if (!app.errorStates.some(state => state.actuator?.ref === errorActuator)) {
                accept('warning', `Error actuator '${errorActuator.name}' is used by no error state.`, { node: errorActuator, property: 'name' });
            }
        });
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
