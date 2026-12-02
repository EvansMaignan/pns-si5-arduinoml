# ArduinoML in Langium

External implementation of ArduinoML: the grammar, validator and generator are in `ArduinoML/src`, the example models and their generated sketches in `scenarios`, the UML diagram of the grammar in `uml`.

```bash
cd ArduinoML
npm run langium:generate && npm run build
./bin/cli generate ../scenarios/EitherButtonAlarm.aml -d ../scenarios/generated
```

## Exception throwing extension

### What the subject asks

Erroneous situations are modeled as special states. These error states are sinks with a numerical code. When the sketch falls into one, a red LED wired on a given port blinks the code (3 blinks for error 3), pauses, and starts again. Acceptance scenario: in a double-door entrance, the two doors must open exclusively; if both are open at the same time, the red LED blinks and the sketch is blocked in an error state.

### How we model it

```
app DoubleDoorError initial state closed {
	bricks
		Actuator led : 11
		StateActuator screen : bus 1
		ErrorLed red : 13
		Sensor door1 : 10
		Sensor door2 : 12
	states
		closed via screen {
			led <= LOW
			door1 is HIGH and door2 is HIGH => doubleDoor
			door1 is HIGH and door2 is LOW => open
			door1 is LOW and door2 is HIGH => open
		}
		...
	errors
		doubleDoor code 3 via screen
}
```

| Choice | Why |
|---|---|
| `ErrorState` is its own subclass of the abstract `State`, declared in a separate `errors` section | The sink is enforced by the abstract syntax: an `ErrorState` has no `actions` or `transitions` feature, so a transition leaving an error cannot even be written. No validation rule is needed for it. |
| A transition reaches an error like any other state (`next=[State]`) | Detecting an error is a condition like any other, so it gets the whole condition language (`and`, `or`, `not`) and its checks. |
| `ErrorLed` is a `Brick` but not an `Actuator` | `Action.actuator` references an `Actuator`, so `red <= HIGH` is rejected by the linker: only the error states drive the LED, the user cannot switch it by mistake. |
| The LED is declared with its pin (`ErrorLed red : 13`) instead of a fixed port | The validator checks its pin against the other bricks like any brick. The subject takes D12 as an example; our scenarios use D12 for a button and put the LED on D13, which is also the LED built into the Uno. |
| `code` is an integer, at least 1 and unique | The code is what the LED shows, so it must be countable and identify one error. |

### Generated code

- `blinkError(code)`: the LED blinks `code` times (200 ms on, 200 ms off), then stays off for 1 s. It blocks for one whole sequence. That is acceptable because an error state is a sink with nothing else to do, and `loop()` calls it again, so the sequence repeats forever.
- `stopActuators()`: every actuator is switched off when the sketch is in an error state. The subject does not ask for it; a blocked system should not keep a buzzer ringing.
- If the error state is linked to a screen (`via screen`), the screen shows `E doubleDoor`, once, when the state is entered.

### Validation

| Check | Level |
|---|---|
| Error states but no `ErrorLed` | error |
| More than one `ErrorLed` | error |
| `ErrorLed` on a pin already used, or reserved by the screen bus | error |
| Code below 1, or used by two error states | error |
| Code above 9 (too many blinks to count) | warning |
| Error state that no transition leads to | warning |
| `ErrorLed` declared without any error state | warning |
| Transition to an error that can never fire | error (truth table, see below) |

### What we add on purpose

1. **A screen that shows the current state** (`StateActuator`, `via screen`), for every state and not only errors. Its messages are checked statically (16 columns, 14 for `E ` + an error name) and its bus pins (D2 to D9) are reserved. This borrows two requirements of the *LCD screen* extension, but we do not claim that extension: it asks to display sensor or actuator values, which we do not do.
2. **Boolean conditions** (`or`, `not`, parentheses) with a truth-table validation. An error is usually a forbidden combination of sensors ("both doors open"), and the normal transitions must exclude it ("exactly one door open"). The validator proves that the transition to the error can fire, and warns when a normal transition overlaps it, i.e. when the order of the lines silently decides between normal behavior and error.
3. **One read per sensor and per tick**, so the error condition and the normal conditions see the same values.

### Limits

- **No recovery.** Error states are sinks, as the subject asks: only a reset of the board leaves them. Leaving an error would need transitions out of it, and the blocking blink would then have to become non-blocking.
- **One code per error state**, shown by one LED. Codes above 9 are allowed but hard to read.
- **Hardware not rechecked.** Both error scenarios compile for an Uno; the blinking has not been checked on the board yet.

## Transition conditions

A transition fires when its condition holds. A condition combines sensor reads with `or`, `and`, `not` and parentheses:

```
button1 is HIGH or button2 is HIGH => on
not (button1 is HIGH or button2 is HIGH) => off
```

### Precedence

| Binding | Operator | C |
|---|---|---|
| loosest | `or` | `\|\|` |
| | `and` | `&&` |
| | `not` | `!` |
| tightest | `sensor is HIGH/LOW`, `( ... )` | |

`a or b and c` reads `a or (b and c)`, and `not b1 is HIGH and b2 is HIGH` reads `(not b1 is HIGH) and b2 is HIGH`. `or` and `and` group from the left, which does not change the result since both are associative. The grammar has one rule per level (`Disjunction`, `Conjunction`, `Negation`, `Atom`), and each level is made of elements of the next one, which gives this precedence.

`scenarios/OperatorPrecedence.aml` shows each tricky case and the C it compiles to.

### Execution

- **One read per tick.** Each sensor used by a transition is read once at the start of `loop()` (`int b1Value = digitalRead(10);`). Every condition sees the same value, even if the pin changes while they are tested.
- **The first transition written wins.** The transitions of a state are tested in the order they are written (`if` / `else if`). The validator warns when two transitions to different states can be true together.
- **Debounce.** A transition fires only if none of the sensors its condition reads took part in a transition that fired less than 200 ms ago, and firing restarts that delay for all of them. In an `or`, a sensor that did not make the condition true is still blocked: `b1 is HIGH or b2 is HIGH` waits for both. This keeps the rule simple and the same as for `and`.

### Validation

Sensors are `HIGH` or `LOW`, so the validator tries every combination of the sensors a condition reads (its truth table, 2^n rows for n sensors). This decides exactly, in every case, whether a condition can be true:

| Case | Example | Level |
|---|---|---|
| Never true | `b1 is HIGH and b1 is LOW` | error: the transition never fires |
| Always true | `b1 is HIGH or b1 is LOW` | warning: the transition fires as soon as the state is entered |
| Hidden by an earlier transition | `b1 is HIGH => s1` then `b1 is HIGH and b2 is HIGH => s2` | warning: the second one never fires |
| Can be true with an earlier transition | `b1 is HIGH => s1` then `b2 is HIGH => s2` | warning: the first one written wins |

Two transitions to the same state are never reported: whichever wins, the sketch goes to the same place. To silence a warning, make the conditions exclusive, e.g. `b1 is HIGH and b2 is LOW => s1`.

### What a condition cannot express

A condition is a boolean formula over the current value of digital sensors. Out of its scope:

- **Time**: holding a button for 2 s, waiting 800 ms. Needs timed transitions (`after 2000 ms => s`).
- **History**: the moment a button is pushed (an edge), counting presses. Needs the previous values of the pins. Counting can be modeled with one state per press.
- **Non-binary values**: temperature, light. Needs analog sensors and comparisons (`temp > 30`), and the truth table would no longer apply as is.
- **Actuators**: a condition reads sensors only. What the actuators do is set by the current state, so reading them would be redundant.

`xor` and `is not` are left out on purpose: `(a and not b) or (not a and b)` and `not b1 is HIGH` (or `b1 is LOW`) already express them.
