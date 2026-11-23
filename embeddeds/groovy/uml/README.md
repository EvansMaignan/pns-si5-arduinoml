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

- Filled diamond: containment. Collection fields hold the children of an element (`App` contains its `Brick`s and `State`s, a `State` its `Action`s and `Transition`s).
- Plain arrow: reference to an element defined elsewhere. Single fields that point to a model class (`App.initial`, `Transition.next`, `Action.actuator`, `Condition.sensor`).
- Hollow triangle: generalization (`Actuator`/`Sensor` are `Brick`s, `SignalTransition`/`TimeTransition` are `Transition`s); dashed: interface realization (`NamedElement`).
- Fields typed by an enumeration (`SIGNAL`) are shown as attributes. `TimeUnit` is only used by the DSL for durations, so it has no link.
