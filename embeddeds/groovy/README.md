# GroovuinoML 
# ArduinoML implementation using Groovy

This project is a quick and dirty implementation of the ArduinoML language using Groovy as a host language.
(Note: groovy means fashionable and exciting)

## Intentions

  * Have the easiest syntax possible, undestandable by any "domain" person (ie. knows what is a sensor, button...)
  * Mix Java and Groovy code to proove it can be used in a Java based application
  * Use method chaining and Groovy's flexible syntax
  * The code could have been shorter in a single file but it is always better to separate the different key parts of the DSL

## Limitations

  * Code completion will not be supported by default by Eclipse. But it is possible to create the associated DSL Descriptor (https://spring.io/blog/2011/05/09/better-dsl-support-in-groovy-eclipse). The DSLD file that you can find in this project works but is not complete. This is more an example than a perfect implementation.
  * The syntax could be improved by using some meta-programming capabilities of Groovy and redefining some reserved keywords like 
  `is`

## Syntax example

```Groovy
sensor "button" pin 9
actuator "led" pin 12

state "on" means led becomes high
state "off" means led becomes low

initial off

from on to off when button becomes high
from off to on when button becomes high

export "Switch!"
```

## Another example
```Groovy
sensor "button" pin 9
actuator "led1" pin 12
actuator "led2" pin 13
actuator "led3" pin 14

state "on" means led1 becomes high and led3 becomes high
state "off" means led1 becomes low and led2 becomes low and led3 becomes low

initial off

from on to off when button becomes high
from off to on when button becomes high

export "Switch!"
```

## An even better example with latest commit, to allow using "" to access values, making the syntax more homogeneous:
```Groovy
sensor "button" pin 9
actuator "led1" pin 12
actuator "led2" pin 13
actuator "led3" pin 14

state "on" means "led1" becomes "high" and "led3" becomes "high"
state "off" means "led1" becomes "low" and "led2" becomes "low" and "led3" becomes "low"

initial "off"

from "on" to "off" when "button" becomes "high"
from "off" to "on" when "button" becomes "high"

export "Switch!"
```

## Requirements

  * The project is delivered as a maven 3 artefact
  * The code relies on the [JVM kernel](https://github.com/mosser/ArduinoML-kernel/tree/master/kernels/jvm) defined in this repository 
    * `mvn install` it before compiling or running this example
  * (The code can be compiled using `mvn clean install`)
  * Or an executable jar can be built using `mvn clean compile assembly:single`
  * Then, to run the Switch example:
    * `java -jar target\dsl-groovy-1.0-jar-with-dependencies.jar scripts\Switch.groovy`
  * ... it is also possible to use the .bat files build.bat and run.bat (Windows)

# Our version: exception throwing and screen messages

The scenarios of the subject and of our extension are in `scenarios`, with the generated sketches in `scenarios/generated`. The language is the same as the Langium one (`externals/langium`): same abstract syntax (the JVM kernel), same generated code, same checks. Its UML diagram is in `uml` and is identical to the Langium one.

## Scenarios

The scenarios use the same bricks and pins as their Langium twins, so a scenario runs on the same wiring in both DSLs. D12 is the LED in `VerySimpleAlarm`, `StateBasedAlarm` and `MultiStateAlarm`, but a button in the other scenarios. Rewire between two scenarios: unplug the button from D12 before uploading a scenario that drives the LED there, otherwise the sketch sets a pin wired to a button as an output.

| Scenario | Shows |
|---|---|
| `VerySimpleAlarm`, `DualCheckAlarm`, `StateBasedAlarm`, `MultiStateAlarm` | The four basic scenarios of the subject |
| `DoubleDoorError`, `ExclusiveButtonsError` | Exception throwing: error states blinking on the `errorLed` |
| `DoorMonitor` | Messages on the LCD screen |
| `EitherButtonAlarm` | `or` conditions. The Langium version stops on `not (button1 is HIGH or button2 is HIGH)`; here it is written `button1 becomes low and button2 becomes low` (De Morgan's law) |

`OperatorPrecedence` exists in Langium only: it shows `not` and parentheses, which this DSL does not have (see Conditions below).

## Syntax

```Groovy
actuator "led" pin 11
errorLed "red" pin 13
screen "lcd" bus 1
sensor "door1" pin 10
sensor "door2" pin 12

state "closed" means led becomes low and lcd shows "D1 ", door1, " D2 ", door2
state "open" means led becomes high and lcd line 2 shows "LED ", led
error "doubleDoor" code 3

initial closed

from closed to doubleDoor when door1 becomes high and door2 becomes high
from closed to open when door1 becomes high and door2 becomes low or door1 becomes low and door2 becomes high
from open to closed when door1 becomes low and door2 becomes low

export "DoubleDoor"
```

- **Conditions**: `and` binds tighter than `or`, so `a and b or c and d` reads `(a and b) or (c and d)`, as in the Langium DSL. There is no `not` and no parentheses: `becomes low` is the negation of `becomes high`, and any condition can be written as an `or` of `and`s. The abstract syntax is the same tree (`OrCondition`, `AndCondition`, `SensorCondition`); only the concrete syntax is smaller.
- **Errors**: `error "name" code n` declares a sink state. Once a transition leads to it, every actuator is switched off and the `errorLed` blinks the code (3 blinks for code 3), pauses 1 s, and starts again, forever. The error is shown by the LED only.
- **Screen**: `lcd shows part, part...` writes a message on line 1, `lcd line 2 shows ...` on line 2. A quoted text is shown as is, a brick name by its value (`HIGH` or `LOW`). The messages are written again on every tick, the rest of the line is filled with spaces, and a line that the state does not write is blanked. When an error is entered, the screen is cleared.
- **Time**: the timed transitions of the original GroovuinoML (`from on to off after 800`) are removed: their generated code did not compile, and they are not part of our extension.

## Validation

`export` checks the model before generating the sketch. Every error is listed and no sketch is written; warnings are printed and the sketch is still generated.

| Check | Level |
|---|---|
| No state, no initial state, a state without action or without transition, a transition without condition | error |
| Two bricks on the same pin, or a brick on a pin of the screen bus (D2 to D9) | error |
| Pin outside 0 to 19 (the digital pins of the Uno, A0 to A5 being 14 to 19) | error |
| Pin 0 or 1 (serial RX and TX, shared with the USB upload) | warning |
| More than one screen, a bus other than BUS 1, more than one error LED | error |
| Error states without an error LED | error |
| Error code below 1, or used twice | error |
| Two values for the same actuator, or two messages on the same line, in one state | error |
| Message with nothing to show (`lcd shows()`) | error |
| Message wider than 16 columns (texts + 4 per value), line other than 1 or 2 | error |
| Value of the error LED in a message | error |
| Text with a character outside printable ASCII (accents): the LCD cannot show it | error |
| A brick or state used for the wrong role (`lcd becomes high`, `led shows "x"`, an error state in `initial` or `from`) | error, when the script runs |
| A name declared twice, or never declared | error, when the script runs |
| A name the sketch already uses (`loop`, `setup`, `currentState`, a C keyword, `<sensor>Value`...) | error |
| Error code above 9, error state never reached, error LED without error state, screen never written | warning |
| A condition that can never be true (`b1 becomes high and b1 becomes low`) | error |
| A condition that is always true, a transition hidden by an earlier one, or two transitions to different states that can be true together | warning |

The conditions are checked with their truth table, as in the Langium validator: sensors are `HIGH` or `LOW`, so trying every combination of the sensors a condition reads (2^n rows) decides exactly whether it can be true. Two transitions to the same state are never reported. The script has no line numbers, so a message names a transition by its rank in the state and its target:

```
warning: State 's0': transition 2, to 's2' never fires: whenever its condition is true, so is the one of transition 1, to 's1', written before it, which wins.
```

The truth table only reads the sensor values, not the debounce guards that the generated `if` adds. Right after a transition, the sensors it read are blocked for 200 ms, so a condition can be false while its sensors say true. Example: `b1 is HIGH or b2 is HIGH => s1`, then `b2 is HIGH => s2`. Entered by a transition that read `b1`, the state cannot take the first one during the delay, and the second one, reported as never firing, goes to `s2`. The warnings hold once the delay is over.

## Generated code

- Each sensor used by a transition or shown on the screen is read once at the start of `loop()` (`int door1Value = digitalRead(10);`), as in the Langium sketch: every condition sees the same value, even if the pin changes while they are tested.

## Build and run

With JDK 8, from `embeddeds/groovy`:

```bash
(cd ../../kernels/jvm && mvn -q clean install)
(cd GroovuinoML && mvn -q clean compile assembly:single)
java -jar GroovuinoML/target/dsl-groovy-1.0-jar-with-dependencies.jar scenarios/DoubleDoorError.groovy > scenarios/generated/DoubleDoorError.ino
```
