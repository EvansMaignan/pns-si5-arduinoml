# ArduinoMl abstract syntax

<!-- Generated from the Langium grammar by `npm run uml` (in `externals/langium/ArduinoML`). Do not edit by hand. -->

Filled diamonds are containments, plain arrows are cross-references resolved by name.

```mermaid
classDiagram
    direction LR
    class Action {
    }
    class Actuator {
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
    class ErrorState {
        +number code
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
    class StateActuator {
        +number bus
    }
    class Transition {
    }
    Brick <|-- Actuator
    Brick <|-- Sensor
    Brick <|-- StateActuator
    State <|-- ErrorState
    State <|-- NormalState
    Action --> "1" Actuator : actuator
    Action *--> "1" Signal : value
    App --> "1" NormalState : initial
    App *--> "1..*" Brick : bricks
    App *--> "1..*" NormalState : states
    App *--> "0..*" ErrorState : errorStates
    Condition --> "1" Sensor : sensor
    Condition *--> "1" Signal : value
    State --> "0..1" StateActuator : actuator
    Transition *--> "1..*" Condition : conditions
    Transition --> "1" State : next
    NormalState *--> "1..*" Action : actions
    NormalState *--> "1..*" Transition : transitions
```
