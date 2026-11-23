# ArduinoMl abstract syntax

<!-- Generated from the Langium grammar by `npm run uml` (in `externals/langium/ArduinoML`). Do not edit by hand. -->

Filled diamonds are containments, plain arrows are cross-references resolved by name.

```mermaid
classDiagram
    direction LR
    class Action {
    }
    class Actuator {
        +string name
        +number outputPin
    }
    class App {
        +string name
    }
    class Brick {
        <<abstract>>
    }
    class Condition {
    }
    class Sensor {
        +string name
        +number inputPin
    }
    class Signal {
        +string value
    }
    class State {
        +string name
    }
    class Transition {
    }
    Brick <|-- Actuator
    Brick <|-- Sensor
    Action --> "1" Actuator : actuator
    Action *--> "1" Signal : value
    App --> "1" State : initial
    App *--> "1..*" Brick : bricks
    App *--> "1..*" State : states
    Condition --> "1" Sensor : sensor
    Condition *--> "1" Signal : value
    State *--> "1..*" Action : actions
    State *--> "1..*" Transition : transitions
    Transition *--> "1..*" Condition : conditions
    Transition --> "1" State : next
```
