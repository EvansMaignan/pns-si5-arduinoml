/*
 * Generates a UML class diagram of the ArduinoML metamodel used by the Groovy internal DSL,
 * i.e. the classes of the JVM kernel (io.github.mosser.arduinoml.kernel), read by reflection.
 *
 * Outputs, next to this script:
 *   - ArduinoML.md  : Mermaid class diagram (rendered by GitHub and the VS Code Markdown preview),
 *   - ArduinoML.dot : Graphviz source, rendered to ArduinoML.svg when the `dot` command is available.
 *
 * Run from embeddeds/groovy, with the GroovuinoML jar built (see README.md in this folder):
 *   java -cp GroovuinoML/target/dsl-groovy-1.0-jar-with-dependencies.jar groovy.ui.GroovyMain uml/generate-uml.groovy
 */
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.util.jar.JarFile

def rootPackage = 'io.github.mosser.arduinoml.kernel'
// The visitor/generator and the samples are tooling, not part of the language metamodel.
def excludedPackages = ["${rootPackage}.generator", "${rootPackage}.samples"]
def outDir = new File(getClass().protectionDomain.codeSource.location.path).parentFile

// ---------------------------------------------------------------- collect the kernel classes
def kernelLocation = Class.forName("${rootPackage}.App").protectionDomain.codeSource.location
def classNames = []
def location = new File(kernelLocation.toURI())
if (location.isDirectory()) {
    location.eachFileRecurse { f -> if (f.name.endsWith('.class')) classNames << (f.path - location.path - '/' - '.class').replace('/', '.') }
} else {
    new JarFile(location).entries().each { e -> if (e.name.endsWith('.class')) classNames << (e.name - '.class').replace('/', '.') }
}
// Interfaces (NamedElement) only give the accessors a Java class needs: the language has no such element, and the
// diagram of the Langium grammar has none.
def namedElement = Class.forName("${rootPackage}.NamedElement")
def classes = classNames
        .findAll { it.startsWith(rootPackage + '.') && !it.contains('$') }
        .findAll { name -> !excludedPackages.any { name.startsWith(it + '.') } }
        .collect { Class.forName(it) }
        .findAll { !it.isInterface() }
        .sort { it.simpleName }
def inModel = { Class c -> classes.contains(c) }
// A Java collection has no lower bound. These lists always hold at least one element, as the `+` of the Langium grammar
// says: the DSL syntax or its validation (GroovuinoMLModel.validate) requires it.
def atLeastOne = ['App.bricks', 'App.states', 'NormalState.actions', 'NormalState.transitions', 'Print.parts']

// ---------------------------------------------------------------- build the UML model
def model = [classes: [], generalizations: [], relations: []]
classes.each { Class c ->
    def kind = c.isEnum() ? 'enumeration' : c.isInterface() ? 'interface' : Modifier.isAbstract(c.modifiers) ? 'abstract' : 'class'
    def cls = [name: c.simpleName, kind: kind, attributes: [], literals: c.isEnum() ? c.enumConstants*.name() : []]
    model.classes << cls
    if (c.superclass && inModel(c.superclass)) model.generalizations << [c.simpleName, c.superclass.simpleName]
    if (c.isEnum()) return

    c.declaredFields.findAll { Field f -> !Modifier.isStatic(f.modifiers) && !f.synthetic }.each { Field f ->
        def many = Collection.isAssignableFrom(f.type)
        Class target = many && f.genericType instanceof ParameterizedType ? f.genericType.actualTypeArguments[0] : f.type
        if (inModel(target) && !target.isEnum()) {
            // Collections hold the children of the element (containment). A single field holds its child too
            // (Transition.condition), unless it points to a named element, defined elsewhere and referenced by its
            // name (Transition.next): the same rule as the cross-references of the Langium grammar.
            def containment = many || !namedElement.isAssignableFrom(target)
            model.relations << [source: c.simpleName, target: target.simpleName, name: f.name, multiplicity: many ? (atLeastOne.contains("${c.simpleName}.${f.name}".toString()) ? '1..*' : '0..*') : '1', containment: containment]
        } else {
            cls.attributes << [name: f.name, type: target.simpleName + (many ? '[]' : '')]
        }
    }
}

// Sorted as the diagram of the Langium grammar, so that both can be compared line by line.
model.generalizations.sort { a, b -> a[1] <=> b[1] ?: a[0] <=> b[0] }
model.relations.sort { a, b -> a.source <=> b.source ?: a.name <=> b.name ?: a.target <=> b.target }

// ---------------------------------------------------------------- Mermaid
def mermaid = ['classDiagram', '    direction LR']
model.classes.each { cls ->
    mermaid << "    class ${cls.name} {"
    if (cls.kind != 'class') mermaid << "        <<${cls.kind}>>"
    cls.attributes.each { mermaid << "        +${it.type} ${it.name}" }
    cls.literals.each { mermaid << "        ${it}" }
    mermaid << '    }'
}
model.generalizations.each { sub, sup -> mermaid << "    ${sup} <|-- ${sub}" }
model.relations.each { r -> mermaid << "    ${r.source} ${r.containment ? '*-->' : '-->'} \"${r.multiplicity}\" ${r.target} : ${r.name}" }

new File(outDir, 'ArduinoML.md').text = ([
        '# ArduinoML metamodel (JVM kernel)', '',
        '<!-- Generated by `uml/generate-uml.groovy` from the kernel classes. Do not edit by hand. -->', '',
        'Filled diamonds are containments, plain arrows are references to elements defined elsewhere.', '',
        '```mermaid'] + mermaid + ['```', '']).join('\n')

// ---------------------------------------------------------------- Graphviz
def esc = { String s -> s.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;') }
def dot = ['digraph ArduinoML {', '    rankdir=LR; nodesep=0.5; ranksep=0.9;',
           '    node [shape=plain, fontname="Helvetica", fontsize=11]; edge [fontname="Helvetica", fontsize=10];']
model.classes.each { cls ->
    def title = cls.kind == 'class' ? "<B>${cls.name}</B>" : "&laquo;${cls.kind}&raquo;<BR/>${cls.kind == 'abstract' ? "<I>${cls.name}</I>" : "<B>${cls.name}</B>"}"
    def body = cls.literals ? cls.literals.collect { "${it}<BR ALIGN=\"LEFT\"/>" }.join('')
            : cls.attributes.collect { "${esc(it.name)} : ${esc(it.type)}<BR ALIGN=\"LEFT\"/>" }.join('')
    dot << "    ${cls.name} [label=<<TABLE BORDER=\"0\" CELLBORDER=\"1\" CELLSPACING=\"0\" CELLPADDING=\"4\">" +
            "<TR><TD BGCOLOR=\"#FFF8DC\">${title}</TD></TR><TR><TD ALIGN=\"LEFT\">${body ?: ' '}</TD></TR></TABLE>>];"
}
model.generalizations.each { sub, sup -> dot << "    ${sub} -> ${sup} [arrowhead=empty];" }
model.relations.each { r ->
    def style = r.containment ? 'arrowtail=diamond, dir=both, arrowhead=vee' : 'arrowhead=vee'
    // The multiplicity stands off the arrowhead, and the name is tied to its line (decorate): with long edges,
    // a free label could sit next to another line.
    dot << "    ${r.source} -> ${r.target} [${style}, label=\"${r.name}\", headlabel=\"${r.multiplicity}\", " +
            "labeldistance=2.2, labelangle=-25, labelfontsize=10, decorate=true];"
}
dot << '}' << ''
def dotFile = new File(outDir, 'ArduinoML.dot')
dotFile.text = dot.join('\n')
println "Generated ${new File(outDir, 'ArduinoML.md')} and ${dotFile}"

try {
    def svg = new File(outDir, 'ArduinoML.svg')
    def process = ['dot', '-Tsvg', dotFile.path, '-o', svg.path].execute()
    process.waitFor()
    println process.exitValue() == 0 ? "Generated ${svg}" : "dot failed: ${process.err.text}"
} catch (IOException ignored) {
    println 'Graphviz `dot` not found: install it (e.g. `brew install graphviz`) to get the SVG.'
}
