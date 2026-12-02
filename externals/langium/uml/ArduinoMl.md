# ArduinoMl abstract syntax

<!-- Generated from the Langium grammar by `npm run uml` (in `externals/langium/ArduinoML`). Do not edit by hand. -->

Filled diamonds are containments, plain arrows are cross-references resolved by name.

```mermaid
classDiagram
    direction LR
    class Action {
        <<abstract>>
    }
    class Actuator {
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
    class DigitalBrick {
        <<abstract>>
        +number pin
    }
    class ErrorLed {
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
    }
    class SensorCondition {
        +"HIGH" | "LOW" value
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
    class WriteAction {
        +"HIGH" | "LOW" value
    }
    Condition <|-- OrCondition
    Condition <|-- AndCondition
    Condition <|-- NotCondition
    Condition <|-- SensorCondition
    Action <|-- WriteAction
    DigitalBrick <|-- Actuator
    Brick <|-- DigitalBrick
    DigitalBrick <|-- ErrorLed
    DigitalBrick <|-- Sensor
    Brick <|-- StateActuator
    State <|-- ErrorState
    State <|-- NormalState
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
    State --> "0..1" StateActuator : actuator
    Transition *--> "1" Condition : condition
    Transition --> "1" State : next
    WriteAction --> "1" Actuator : actuator
    NormalState *--> "1..*" Action : actions
    NormalState *--> "1..*" Transition : transitions
```
