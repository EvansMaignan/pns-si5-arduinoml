import { ValidationAcceptor, ValidationChecks } from 'langium';
import { ArduinoMlAstType, App, isErrorLed, isErrorState, isNormalState } from './generated/ast';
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
        const errorLeds = app.bricks.filter(isErrorLed);
        const errorStates = app.states.filter(isErrorState);
        for (const led of errorLeds.slice(1)) {
            accept('error', 'Only one ErrorLed can be declared.', { node: led, property: 'name' });
        }
        if (errorStates.length > 0 && errorLeds.length === 0) {
            accept('error', 'Error states need an ErrorLed brick to blink their code.', { node: app, property: 'name' });
        }
        const targets = new Set(app.states.filter(isNormalState)
            .flatMap(s => s.transitions.map(t => t.next.ref)));
        const seen = new Set<number>();
        for (const state of errorStates) {
            if (state.code < 1) {
                accept('error', 'An error code must be at least 1 (it is the number of blinks).', { node: state, property: 'code' });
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
