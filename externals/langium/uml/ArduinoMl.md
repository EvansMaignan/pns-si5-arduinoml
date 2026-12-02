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
    class BrickValue {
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
        +number line [0..1]
    }
    class Screen {
        +number bus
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
    class Text {
        +string value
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
    Action <|-- Print
    Action <|-- WriteAction
    DigitalBrick <|-- Actuator
    Brick <|-- DigitalBrick
    DigitalBrick <|-- ErrorLed
    Brick <|-- Screen
    DigitalBrick <|-- Sensor
    MessagePart <|-- BrickValue
    MessagePart <|-- Text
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
    Transition *--> "1" Condition : condition
    Transition --> "1" State : next
    Print --> "1" Screen : screen
    Print *--> "1..*" MessagePart : parts
    WriteAction --> "1" Actuator : actuator
    BrickValue --> "1" DigitalBrick : brick
    NormalState *--> "1..*" Action : actions
    NormalState *--> "1..*" Transition : transitions
```
