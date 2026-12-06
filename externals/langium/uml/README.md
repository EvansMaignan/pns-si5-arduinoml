# UML diagram of the grammar

Class diagram of the abstract syntax described by the Langium grammar
(`ArduinoML/src/language-server/arduino-ml.langium`). The classes are the AST types declared at the top of the grammar (`interface ...`), the same as in `generated/ast.ts`. An interface extended by another one is abstract.

| File | Content |
|---|---|
| `ArduinoMl.md` | Mermaid class diagram, rendered by GitHub and the VS Code Markdown preview |
| `ArduinoMl.svg` | Image of the diagram, for the report |
| `ArduinoMl.dot` | Graphviz source of the SVG |

## Regenerate after changing the grammar

```bash
cd externals/langium/ArduinoML
npm run uml
```

The SVG requires Graphviz (`brew install graphviz`). Without it, only the Markdown and DOT files are produced.

To generate the diagram of another grammar: `node out/uml/generate-uml.js <grammar.langium> <output directory>`.

## Reading the diagram

- Filled diamond: containment (the child is written inside its parent, e.g. `App` contains its `NormalState`s, a `Transition` its `Condition`).
- Plain arrow: cross-reference resolved by name (e.g. `Transition.next` points to an existing `State`).
- Hollow triangle: generalization (`Sensor`, `Actuator` and `ErrorLed` extend `DigitalBrick`, which extends `Brick`).
- A union of keywords declared as a type (`type SIGNAL = 'HIGH' | 'LOW'`) is an enumeration, and the attributes that list the same keywords are typed by it.

## Same diagram as the JVM kernel

The Groovy DSL builds the classes of the JVM kernel, which have their own diagram (`embeddeds/groovy/uml`). Both generators follow the same conventions, so the two Mermaid diagrams are identical, line for line:

- primitive types are named as in Java (`String`, `int`);
- a list is `1..*` when the grammar requires at least one element (`+`), else `0..*`. A Java collection has no lower bound, so the Groovy generator lists these lists by name (`atLeastOne`), the DSL syntax or its validation requiring them;
- an optional attribute with a default value (`Print.line`, 1 when not written) is shown like a required one;
- classes, generalizations and relations are sorted by name.

Check, from the root of the repository:

```bash
diff <(sed -n '/```mermaid/,/```$/p' externals/langium/uml/ArduinoMl.md) <(sed -n '/```mermaid/,/```$/p' embeddeds/groovy/uml/ArduinoML.md)
```
