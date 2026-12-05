// Basic scenario 4: multi-state alarm
// Pushing the button starts the buzzer.
// Pushing it again stops the buzzer and switches the LED on.
// Pushing it again switches the LED off and the system is ready to buzz again.
// The "Pressed" states wait for the button to be released, so that holding
// the button down moves forward only once.
actuator "led" pin 12
actuator "buzzer" pin 11
sensor "button" pin 10

state "off" means led becomes low and buzzer becomes low
state "buzzPressed" means led becomes low and buzzer becomes high
state "buzz" means led becomes low and buzzer becomes high
state "ledPressed" means led becomes high and buzzer becomes low
state "ledOn" means led becomes high and buzzer becomes low
state "offPressed" means led becomes low and buzzer becomes low

initial off

from off to buzzPressed when button becomes high
from buzzPressed to buzz when button becomes low
from buzz to ledPressed when button becomes high
from ledPressed to ledOn when button becomes low
from ledOn to offPressed when button becomes high
from offPressed to off when button becomes low

export "MultiStateAlarm"
