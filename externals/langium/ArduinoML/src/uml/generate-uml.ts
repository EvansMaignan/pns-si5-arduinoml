/**
 * Generates a UML class diagram of the abstract syntax defined by the Langium grammar.
 *
 * The AST types are collected by Langium itself, declared or inferred (the same types as `generated/ast.ts`), then printed as:
 *   - a Mermaid class diagram embedded in Markdown (rendered by GitHub and VS Code),
 *   - a Graphviz DOT file, rendered to SVG when the `dot` command is available.
 *
 * Usage: node out/uml/generate-uml.js [grammar.langium] [output directory]
 */
import { execFileSync } from 'child_process';
import fs from 'fs';
import path from 'path';
import { AstNode, createLangiumGrammarServices, getContainerOfType, Grammar, GrammarAST, streamAllContents } from 'langium';
import { NodeFileSystem } from 'langium/node';
import { collectAst, isInterfaceType, Property, PropertyType } from 'langium/lib/grammar/type-system';
import { URI } from 'vscode-uri';

type Attribute = { name: string; type: string; optional: boolean };
type Relation = { source: string; target: string; name: string; multiplicity: string; containment: boolean };
type ClassModel = { name: string; abstract: boolean; attributes: Attribute[]; literals?: string[] };
type UmlModel = { classes: ClassModel[]; generalizations: [sub: string, sup: string][]; relations: Relation[] };

async function parseGrammar(grammarPath: string): Promise<Grammar> {
    const services = createLangiumGrammarServices(NodeFileSystem).grammar;
    const document = services.shared.workspace.LangiumDocuments.getOrCreateDocument(URI.file(path.resolve(grammarPath)));
    await services.shared.workspace.DocumentBuilder.build([document], { validationChecks: 'all' });
    const errors = (document.diagnostics ?? []).filter(d => d.severity === 1);
    if (errors.length > 0) {
        throw new Error(errors.map(e => `line ${e.range.start.line + 1}: ${e.message}`).join('\n'));
    }
    return document.parseResult.value as Grammar;
}

function assignsFeature(element: AstNode, feature: string): boolean {
    return [element, ...streamAllContents(element)].some(n => GrammarAST.isAssignment(n) && n.feature === feature);
}

/** True when the assignment sits under a `?`/`*` cardinality or in one branch of an alternative. */
function isOptionalOccurrence(node: AstNode): boolean {
    for (let current: AstNode | undefined = node; current && !GrammarAST.isParserRule(current); current = current.$container) {
        const cardinality = (current as { cardinality?: string }).cardinality;
        if (cardinality === '?' || cardinality === '*') {
            return true;
        }
        // A branch of an alternative is optional, unless every branch assigns the same feature
        // (e.g. `bricks+=NormalActuator | bricks+=Sensor`).
        const parent = current.$container;
        if (GrammarAST.isAlternatives(parent) && GrammarAST.isAssignment(node)
            && !parent.elements.every(alt => assignsFeature(alt, node.feature))) {
            return true;
        }
    }
    return false;
}

/**
 * A list is 1..* when the grammar always assigns it at least once (`+`, or a first assignment outside a `*`),
 * else 0..*. The diagram of the JVM kernel lists the same lower bounds (generate-uml.groovy).
 */
function multiplicity(property: Property, type: PropertyType, assignments: AstNode[]): string {
    // A declared property points to its declaration: read the grammar assignments instead.
    const nodes = assignments.length > 0 ? assignments : [...property.astNodes];
    const required = nodes.some(node => !isOptionalOccurrence(node));
    if (type.array) {
        return required ? '1..*' : '0..*';
    }
    return required && !property.optional ? '1' : '0..1';
}

// Primitive types are named as in Java, like in the diagram of the JVM kernel.
const JAVA_TYPES: Record<string, string> = { string: 'String', number: 'int', boolean: 'boolean' };

/** Key of a union of keywords, whatever the order of its literals: 'HIGH' | 'LOW'. */
function literalKey(literals: string[]): string {
    return [...literals].sort().join(' | ');
}

function buildModel(grammar: Grammar): UmlModel {
    const astTypes = collectAst(grammar);
    // Assignments of each parser rule, by "<returned type>.<feature>".
    const assignments = new Map<string, AstNode[]>();
    for (const node of streamAllContents(grammar)) {
        if (GrammarAST.isAssignment(node)) {
            const rule = getContainerOfType(node, GrammarAST.isParserRule);
            const returned = rule?.returnType?.ref;
            const key = `${returned && 'name' in returned ? returned.name : rule?.name}.${node.feature}`;
            assignments.set(key, [...(assignments.get(key) ?? []), node]);
        }
    }
    const typeNames = new Set([...astTypes.interfaces, ...astTypes.unions].map(t => t.name));
    const model: UmlModel = { classes: [], generalizations: [], relations: [] };

    // A union of keywords (e.g. SIGNAL = 'HIGH' | 'LOW') is an enumeration. The attributes that list the same
    // keywords are typed by it.
    const enumerations = new Map<string, string>();
    for (const union of astTypes.unions) {
        const literals = union.alternatives.flatMap(alt => alt.types);
        if (literals.every(t => t.startsWith("'"))) {
            enumerations.set(literalKey(literals), union.name);
            model.classes.push({ name: union.name, abstract: false, attributes: [], literals: literals.map(t => t.replace(/'/g, '')) });
        }
    }
    // The other union types (e.g. Condition = A | B) become abstract classes specialized by their alternatives.
    for (const union of astTypes.unions.filter(u => !enumerations.has(literalKey(u.alternatives.flatMap(alt => alt.types))))) {
        model.classes.push({ name: union.name, abstract: true, attributes: [] });
        for (const sub of union.alternatives.flatMap(alt => alt.types).filter(t => typeNames.has(t))) {
            model.generalizations.push([sub, union.name]);
        }
    }

    for (const type of astTypes.interfaces.filter(isInterfaceType)) {
        const cls: ClassModel = { name: type.name, abstract: false, attributes: [] };
        model.classes.push(cls);
        for (const sup of type.printingSuperTypes) {
            if (!model.generalizations.some(([s, p]) => s === type.name && p === sup)) {
                model.generalizations.push([type.name, sup]);
            }
        }
        for (const property of type.properties) {
            for (const alt of property.typeAlternatives) {
                const modelTypes = alt.types.filter(t => typeNames.has(t));
                if (modelTypes.length === 0) {
                    const literal = alt.types.map(t => JAVA_TYPES[t] ?? t).join(' | ');
                    cls.attributes.push({ name: property.name, type: alt.array ? `${literal}[]` : literal, optional: property.optional });
                    continue;
                }
                for (const target of modelTypes) {
                    model.relations.push({
                        source: type.name,
                        target,
                        name: property.name,
                        multiplicity: multiplicity(property, alt, assignments.get(`${type.name}.${property.name}`) ?? []),
                        containment: !alt.reference
                    });
                }
            }
        }
    }
    // A declared interface extended by another one is abstract: no rule creates it directly.
    for (const cls of model.classes) {
        cls.abstract ||= model.generalizations.some(([, sup]) => sup === cls.name);
    }
    // Drop a generalization already implied by another path (e.g. NormalActuator -> Actuator -> Brick).
    const parents = (name: string) => model.generalizations.filter(([sub]) => sub === name).map(([, sup]) => sup);
    const reaches = (from: string, to: string): boolean => parents(from).some(p => p === to || reaches(p, to));
    model.generalizations = model.generalizations.filter(([sub, sup]) => !parents(sub).some(p => p !== sup && reaches(p, sup)));
    // Merge attributes that differ only by their literal alternatives (e.g. value: 'HIGH' | 'LOW').
    for (const cls of model.classes) {
        const merged = new Map<string, Attribute>();
        for (const attr of cls.attributes) {
            const known = merged.get(attr.name);
            merged.set(attr.name, known ? { ...known, type: `${known.type} | ${attr.type}` } : attr);
        }
        cls.attributes = [...merged.values()].map(attr => ({ ...attr, type: enumerations.get(literalKey(attr.type.split(' | '))) ?? attr.type }));
    }
    // Sorted by code point, as String.compareTo in Java, so that the diagram of the JVM kernel, sorted the same
    // way, can be compared line by line.
    const compare = (a: string, b: string) => a < b ? -1 : a > b ? 1 : 0;
    model.classes.sort((a, b) => compare(a.name, b.name));
    model.generalizations.sort(([s1, p1], [s2, p2]) => compare(p1, p2) || compare(s1, s2));
    model.relations.sort((a, b) => compare(a.source, b.source) || compare(a.name, b.name) || compare(a.target, b.target));
    return model;
}

function toMermaid(model: UmlModel, grammarName: string): string {
    const lines = ['classDiagram', `    direction LR`];
    for (const cls of model.classes) {
        lines.push(`    class ${cls.name} {`);
        if (cls.abstract) {
            lines.push('        <<abstract>>');
        }
        if (cls.literals) {
            lines.push('        <<enumeration>>', ...cls.literals.map(l => `        ${l}`));
        }
        // An optional attribute (e.g. Print.line) has a default value: it is shown like a required one, as in Java.
        for (const attr of cls.attributes) {
            lines.push(`        +${attr.type.replace(/'/g, '"')} ${attr.name}`);
        }
        lines.push('    }');
    }
    for (const [sub, sup] of model.generalizations) {
        lines.push(`    ${sup} <|-- ${sub}`);
    }
    for (const r of model.relations) {
        const arrow = r.containment ? '*-->' : '-->';
        lines.push(`    ${r.source} ${arrow} "${r.multiplicity}" ${r.target} : ${r.name}`);
    }
    return [
        `# ${grammarName} abstract syntax`,
        '',
        '<!-- Generated from the Langium grammar by `npm run uml` (in `externals/langium/ArduinoML`). Do not edit by hand. -->',
        '',
        'Filled diamonds are containments, plain arrows are cross-references resolved by name.',
        '',
        '```mermaid',
        ...lines,
        '```',
        ''
    ].join('\n');
}

function escapeHtml(text: string): string {
    return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function toDot(model: UmlModel, grammarName: string): string {
    const lines = [
        `digraph ${grammarName} {`,
        '    rankdir=LR; nodesep=0.5; ranksep=0.9;',
        '    fontname="Helvetica"; node [shape=plain, fontname="Helvetica", fontsize=11]; edge [fontname="Helvetica", fontsize=10];'
    ];
    for (const cls of model.classes) {
        const title = cls.abstract ? `<I>${cls.name}</I>` : `<B>${cls.name}</B>`;
        const stereotype = cls.abstract ? '&laquo;abstract&raquo;<BR/>' : cls.literals ? '&laquo;enumeration&raquo;<BR/>' : '';
        const attrs = cls.literals
            ? cls.literals.map(l => `${l}<BR ALIGN="LEFT"/>`).join('')
            : cls.attributes.map(a => `${escapeHtml(a.name)} : ${escapeHtml(a.type)}<BR ALIGN="LEFT"/>`).join('');
        lines.push(`    ${cls.name} [label=<<TABLE BORDER="0" CELLBORDER="1" CELLSPACING="0" CELLPADDING="4">`
            + `<TR><TD BGCOLOR="#FFF8DC">${stereotype}${title}</TD></TR>`
            + `<TR><TD ALIGN="LEFT">${attrs || ' '}</TD></TR></TABLE>>];`);
    }
    for (const [sub, sup] of model.generalizations) {
        lines.push(`    ${sub} -> ${sup} [arrowhead=empty];`);
    }
    for (const r of model.relations) {
        const style = r.containment ? 'arrowtail=diamond, dir=both, arrowhead=vee' : 'arrowhead=vee';
        // The multiplicity stands off the arrowhead, and the name is tied to its line (decorate): with long edges,
        // a free label could sit next to another line.
        lines.push(`    ${r.source} -> ${r.target} [${style}, label="${r.name}", headlabel="${r.multiplicity}", `
            + 'labeldistance=2.2, labelangle=-25, labelfontsize=10, decorate=true];');
    }
    lines.push('}', '');
    return lines.join('\n');
}

async function main(): Promise<void> {
    const grammarPath = process.argv[2] ?? 'src/language-server/arduino-ml.langium';
    const outDir = process.argv[3] ?? '../uml';
    const grammar = await parseGrammar(grammarPath);
    const model = buildModel(grammar);

    fs.mkdirSync(outDir, { recursive: true });
    const base = path.join(outDir, grammar.name ?? 'grammar');
    fs.writeFileSync(`${base}.md`, toMermaid(model, grammar.name ?? 'Grammar'));
    fs.writeFileSync(`${base}.dot`, toDot(model, grammar.name ?? 'Grammar'));
    console.log(`Generated ${base}.md and ${base}.dot`);

    try {
        execFileSync('dot', ['-Tsvg', `${base}.dot`, '-o', `${base}.svg`]);
        console.log(`Generated ${base}.svg`);
    } catch {
        console.warn('Graphviz `dot` not found: install it (e.g. `brew install graphviz`) to get the SVG.');
    }
}

main().catch(error => {
    console.error(error instanceof Error ? error.message : error);
    process.exit(1);
});
