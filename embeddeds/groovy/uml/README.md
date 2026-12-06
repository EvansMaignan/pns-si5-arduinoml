# UML diagram of the metamodel

Class diagram of the ArduinoML metamodel used by the Groovy internal DSL. An internal DSL has no grammar: its abstract syntax is the set of JVM kernel classes (`kernels/jvm`, package `io.github.mosser.arduinoml.kernel`) that the DSL scripts instantiate. The diagram is read from these classes by reflection, so it follows the kernel when it changes. The visitor/generator and the samples are left out.

| File | Content |
|---|---|
| `ArduinoML.md` | Mermaid class diagram, rendered by GitHub and the VS Code Markdown preview |
| `ArduinoML.svg` | Image of the diagram, for the report |
| `ArduinoML.dot` | Graphviz source of the SVG |
| `generate-uml.groovy` | The generator |

## Regenerate after changing the kernel

GroovuinoML requires JDK 8 (Groovy 2.3 and `groovy-eclipse-compiler`). From `embeddeds/groovy`:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)
(cd ../../kernels/jvm && mvn -q install)
(cd GroovuinoML && mvn -q clean compile assembly:single)
$JAVA_HOME/bin/java -cp GroovuinoML/target/dsl-groovy-1.0-jar-with-dependencies.jar groovy.ui.GroovyMain uml/generate-uml.groovy
```

The SVG requires Graphviz (`brew install graphviz`). Without it, only the Markdown and DOT files are produced.

## Reading the diagram

- Multiplicities: `1` for a single field, `1..*` for a list that holds at least one element (the same as the `+` of the Langium grammar, listed in `atLeastOne` of the generator), `0..*` for the others (`App.errorStates`).
- Filled diamond: containment. Collection fields hold the children of an element (`App` contains its `Brick`s and states, a `NormalState` its `Action`s and `Transition`s). A single field that points to an unnamed element holds it too (`Transition.condition`, `AndCondition.left`).
- Plain arrow: reference to a named element defined elsewhere (`App.initial`, `Transition.next`, `WriteAction.actuator`, `SensorCondition.sensor`).
- Hollow triangle: generalization (`Actuator`, `Sensor` and `ErrorLed` are `DigitalBrick`s, which are `Brick`s).
- Fields typed by an enumeration (`SIGNAL`) are shown as attributes.
- Interfaces (`NamedElement`) are left out: they only give the accessors a Java class needs.

The diagram follows the same conventions as the one of the Langium grammar (`externals/langium/uml`), and the two Mermaid diagrams are identical: see the README there for the conventions and the command that compares them.
