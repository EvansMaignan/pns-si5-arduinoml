// Screen scenario: the double door of DoubleDoorError, monitored on a screen.
// The screen (BUS 1, pins D2 to D9) shows the value of both doors on line 1,
// and the LED and the state on line 2:
//   D1 HIGH D2 LOW
//   LED HIGH open
// If both doors are open at the same time, the sketch enters the error state:
// the LED goes off, the screen is cleared, and the red LED (D13) blinks the
// error code 3 forever.
actuator "led" pin 11
screen "lcd" bus 1
errorLed "red" pin 13
sensor "door1" pin 10
sensor "door2" pin 12

state "closed" means led becomes low and lcd shows "D1 ", door1, " D2 ", door2 and lcd line 2 shows "LED ", led, " closed"
state "open" means led becomes high and lcd shows "D1 ", door1, " D2 ", door2 and lcd line 2 shows "LED ", led, " open"
error "doubleDoor" code 3

initial closed

from closed to doubleDoor when door1 becomes high and door2 becomes high
from closed to open when door1 becomes high and door2 becomes low or door1 becomes low and door2 becomes high
from open to doubleDoor when door1 becomes high and door2 becomes high
from open to closed when door1 becomes low and door2 becomes low

export "DoorMonitor"
