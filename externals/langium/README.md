# ArduinoML in Langium

External implementation of ArduinoML: the grammar, validator and generator are in `ArduinoML/src`, the example models and their generated sketches in `scenarios`, the UML diagram of the grammar in `uml`.

```bash
cd ArduinoML
npm run langium:generate && npm run build
./bin/cli generate ../scenarios/EitherButtonAlarm.aml -d ../scenarios/generated
```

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
