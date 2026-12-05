// Basic scenario 1: very simple alarm
// Pushing the button activates the LED and the buzzer.
// Releasing the button switches both actuators off.
actuator "led" pin 12
actuator "buzzer" pin 11
sensor "button" pin 10

state "off" means led becomes low and buzzer becomes low
state "on" means led becomes high and buzzer becomes high

initial off

from off to on when button becomes high
from on to off when button becomes low

export "VerySimpleAlarm"
