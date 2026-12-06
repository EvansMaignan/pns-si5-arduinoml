// Extension scenario: exception throwing (exclusive buttons)
// The light is on D11, the buttons on D10 and D12.
// - Hold A alone, or B alone: the light is on. Moving from one button to the
//   other, even quickly, keeps it on.
// - Release the button: the light is off.
// - Push A and B together: error, the light goes off, and the red LED (D13)
//   blinks once, pauses, and starts again (error code 1), forever.
actuator "light" pin 11
errorLed "red" pin 13
sensor "btnA" pin 10
sensor "btnB" pin 12

state "idle" means light becomes low
state "pressA" means light becomes high
state "pressB" means light becomes high
error "bothPressed" code 1

initial idle

from idle to bothPressed when btnA becomes high and btnB becomes high
from idle to pressA when btnA becomes high and btnB becomes low
from idle to pressB when btnA becomes low and btnB becomes high
from pressA to bothPressed when btnA becomes high and btnB becomes high
from pressA to pressB when btnA becomes low and btnB becomes high
from pressA to idle when btnA becomes low and btnB becomes low
from pressB to bothPressed when btnA becomes high and btnB becomes high
from pressB to pressA when btnA becomes high and btnB becomes low
from pressB to idle when btnA becomes low and btnB becomes low

export "ExclusiveButtonsError"
