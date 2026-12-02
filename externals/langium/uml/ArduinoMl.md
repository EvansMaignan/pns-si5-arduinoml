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
    class AndCondition {
    }
    class App {
        +string name
    }
    class Brick {
        <<abstract>>
        +string name
    }
    class Condition {
        <<abstract>>
    }
    class ErrorLed {
        +number outputPin
    }
    class ErrorState {
        +number code
    }
    class NormalState {
    }
    class NotCondition {
    }
    class OrCondition {
    }
    class Sensor {
        +number inputPin
    }
    class SensorCondition {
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
    Condition <|-- OrCondition
    Condition <|-- AndCondition
    Condition <|-- NotCondition
    Condition <|-- SensorCondition
    Brick <|-- Actuator
    Brick <|-- ErrorLed
    Brick <|-- Sensor
    Brick <|-- StateActuator
    State <|-- ErrorState
    State <|-- NormalState
    Action --> "1" Actuator : actuator
    Action *--> "1" Signal : value
    AndCondition *--> "1" Condition : left
    AndCondition *--> "1" Condition : right
    App --> "1" NormalState : initial
    App *--> "1..*" Brick : bricks
    App *--> "1..*" NormalState : states
    App *--> "0..*" ErrorState : errorStates
    NotCondition *--> "1" Condition : operand
    OrCondition *--> "1" Condition : left
    OrCondition *--> "1" Condition : right
    SensorCondition --> "1" Sensor : sensor
    SensorCondition *--> "1" Signal : value
    State --> "0..1" StateActuator : actuator
    Transition *--> "1" Condition : condition
    Transition --> "1" State : next
    NormalState *--> "1..*" Action : actions
    NormalState *--> "1..*" Transition : transitions
```
