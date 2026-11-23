# UML diagram of the grammar

Class diagram of the abstract syntax described by the Langium grammar
(`ArduinoML/src/language-server/arduino-ml.langium`). The classes are the AST types Langium infers from the grammar, the same as in `generated/ast.ts`.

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

- Filled diamond: containment (the child is written inside its parent, e.g. `App` contains its `State`s).
- Plain arrow: cross-reference resolved by name (e.g. `Transition.next` points to an existing `State`).
- Hollow triangle: generalization (`Actuator` and `Sensor` are the alternatives of the `Brick` rule).
- Multiplicities are read from the grammar: `x+=X (x+=X)*` gives `1..*`, `(x+=X)*` gives `0..*`, `(...)?` gives `0..1`.
