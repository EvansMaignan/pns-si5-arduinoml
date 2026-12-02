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
        +String name
    }
    class Brick {
        <<abstract>>
        +String name
    }
    class BrickValue {
    }
    class Condition {
        <<abstract>>
    }
    class DigitalBrick {
        <<abstract>>
        +int pin
    }
    class ErrorLed {
    }
    class ErrorState {
        +int code
    }
    class MessagePart {
        <<abstract>>
    }
    class NormalState {
    }
    class NotCondition {
    }
    class OrCondition {
    }
    class Print {
        +int line
    }
    class SIGNAL {
        <<enumeration>>
        HIGH
        LOW
    }
    class Screen {
        +int bus
    }
    class Sensor {
    }
    class SensorCondition {
        +SIGNAL value
    }
    class State {
        <<abstract>>
        +String name
    }
    class Text {
        +String value
    }
    class Transition {
    }
    class WriteAction {
        +SIGNAL value
    }
    Action <|-- Print
    Action <|-- WriteAction
    Brick <|-- DigitalBrick
    Brick <|-- Screen
    Condition <|-- AndCondition
    Condition <|-- NotCondition
    Condition <|-- OrCondition
    Condition <|-- SensorCondition
    DigitalBrick <|-- Actuator
    DigitalBrick <|-- ErrorLed
    DigitalBrick <|-- Sensor
    MessagePart <|-- BrickValue
    MessagePart <|-- Text
    State <|-- ErrorState
    State <|-- NormalState
    AndCondition *--> "1" Condition : left
    AndCondition *--> "1" Condition : right
    App *--> "0..*" Brick : bricks
    App *--> "0..*" ErrorState : errorStates
    App --> "1" NormalState : initial
    App *--> "0..*" NormalState : states
    BrickValue --> "1" DigitalBrick : brick
    NormalState *--> "0..*" Action : actions
    NormalState *--> "0..*" Transition : transitions
    NotCondition *--> "1" Condition : operand
    OrCondition *--> "1" Condition : left
    OrCondition *--> "1" Condition : right
    Print *--> "0..*" MessagePart : parts
    Print --> "1" Screen : screen
    SensorCondition --> "1" Sensor : sensor
    Transition *--> "1" Condition : condition
    Transition --> "1" State : next
    WriteAction --> "1" Actuator : actuator
```
