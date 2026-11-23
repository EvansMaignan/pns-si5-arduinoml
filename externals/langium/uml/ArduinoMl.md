# ArduinoMl abstract syntax

<!-- Generated from the Langium grammar by `npm run uml` (in `externals/langium/ArduinoML`). Do not edit by hand. -->

Filled diamonds are containments, plain arrows are cross-references resolved by name.

```mermaid
classDiagram
    direction LR
    class Action {
    }
    class Actuator {
        <<abstract>>
        +number outputPin
    }
    class App {
        +string name
    }
    class Brick {
        <<abstract>>
        +string name
    }
    class Condition {
    }
    class ErrorLed {
    }
    class ErrorState {
        +number code
    }
    class NormalActuator {
    }
    class NormalState {
    }
    class Sensor {
        +number inputPin
    }
    class Signal {
        +string value
    }
    class State {
        <<abstract>>
        +string name
    }
    class Transition {
    }
    Brick <|-- Actuator
    Actuator <|-- ErrorLed
    Actuator <|-- NormalActuator
    Brick <|-- Sensor
    State <|-- ErrorState
    State <|-- NormalState
    Action --> "1" NormalActuator : actuator
    Action *--> "1" Signal : value
    App --> "1" NormalState : initial
    App *--> "1..*" Brick : bricks
    App *--> "1..*" State : states
    Condition --> "1" Sensor : sensor
    Condition *--> "1" Signal : value
    Transition *--> "1..*" Condition : conditions
    Transition --> "1" State : next
    NormalState *--> "1..*" Action : actions
    NormalState *--> "1..*" Transition : transitions
```
