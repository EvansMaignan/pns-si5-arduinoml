// Basic scenario 3: state-based alarm
// Pushing the button once switches the LED on.
// Pushing it again switches the LED off.
// The "Pressed" states wait for the button to be released, so that holding
// the button down toggles the LED only once.
actuator "led" pin 12
sensor "button" pin 10

state "off" means led becomes low
state "onPressed" means led becomes high
state "on" means led becomes high
state "offPressed" means led becomes low

initial off

from off to onPressed when button becomes high
from onPressed to on when button becomes low
from on to offPressed when button becomes high
from offPressed to off when button becomes low

export "StateBasedAlarm"
