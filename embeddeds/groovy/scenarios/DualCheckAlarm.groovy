// Basic scenario 2: dual-check alarm
// The buzzer rings if and only if both buttons are pushed at the same time.
// Releasing at least one of the buttons stops the sound.
actuator "buzzer" pin 11
sensor "button1" pin 10
sensor "button2" pin 12

state "off" means buzzer becomes low
state "on" means buzzer becomes high

initial off

from off to on when button1 becomes high and button2 becomes high
from on to off when button1 becomes low
from on to off when button2 becomes low

export "DualCheckAlarm"
