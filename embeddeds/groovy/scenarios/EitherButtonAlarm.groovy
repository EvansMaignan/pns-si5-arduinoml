// Extra scenario (not an extension of the subject): boolean conditions with or
// The buzzer rings as soon as at least one of the two buttons is pushed.
// It stops only when neither button is pushed any more.
// The Langium version stops on "not (button1 is HIGH or button2 is HIGH)".
// The Groovy DSL has no not and no parentheses: by De Morgan's law, the same
// condition is written "button1 becomes low and button2 becomes low".
actuator "buzzer" pin 11
sensor "button1" pin 10
sensor "button2" pin 12

state "off" means buzzer becomes low
state "on" means buzzer becomes high

initial off

from off to on when button1 becomes high or button2 becomes high
from on to off when button1 becomes low and button2 becomes low

export "EitherButtonAlarm"
