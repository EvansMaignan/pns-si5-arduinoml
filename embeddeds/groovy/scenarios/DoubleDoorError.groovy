// Extension scenario: exception throwing (double door)
// A LED is lit while one door is open. If both doors are open at the same
// time, the sketch enters the error state: every actuator is switched off, and
// the red LED (D13) blinks 3 times, pauses, and starts again (error code 3),
// forever.
actuator "led" pin 11
errorLed "red" pin 13
sensor "door1" pin 10
sensor "door2" pin 12

state "closed" means led becomes low
state "open" means led becomes high
error "doubleDoor" code 3

initial closed

from closed to doubleDoor when door1 becomes high and door2 becomes high
from closed to open when door1 becomes high and door2 becomes low or door1 becomes low and door2 becomes high
from open to doubleDoor when door1 becomes high and door2 becomes high
from open to closed when door1 becomes low and door2 becomes low

export "DoubleDoorError"
