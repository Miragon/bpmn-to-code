# 2. Hexagonal core with a plugin facade, enforced by ArchUnit

## Context

One code base serves three process engines, three output languages and four callers (Gradle, Maven, web, testing library). Engines and languages change independently of each other and of the rules that decide what a valid process model is. The callers must not be able to reach into the generator's internals, because every class they touch becomes hard to change ([record 1](001-product-surfaces-and-distribution.md)).

## Decision

`bpmn-to-code-core` is a hexagon with three layers:

- **Domain** (`domain`): the process model, the validation rules and the naming logic. It imports nothing but the Kotlin and Java standard libraries, the kotlin-logging facade and itself.
- **Application** (`application`): one inbound port per use case, the outbound ports, and one service per use case.
- **Adapters** (`adapter`): outbound adapters for BPMN reading, code generation and the file system; inbound adapters named `*Plugin`.

**The inbound `*Plugin` classes are the facade.** Other modules may import core's `domain` and `adapter.inbound` packages and nothing else.

**There is no dependency injection framework.** A service names its outbound adapters as default values of its constructor parameters, and a plugin does the same with its service. The application layer is therefore allowed to import outbound adapters. What stays strict is the type: a constructor parameter is always typed as the port, never as the adapter or service behind it, so tests and callers can pass another implementation.

**Each use case exists for the file system and in memory.** Generating code has a port, a service and a plugin that read and write files, and a second set that takes BPMN content and returns the generated text. Services do not call each other, so the two pipelines are written out twice rather than shared. To keep that cheap, what a pipeline decides lives outside the services: the domain's `BpmnValidationService` selects, validates and orders the models, and one call of `GenerateApiCodePort.generate` renders a whole run. The two services differ only in where the BPMN comes from and where the files go.

**The rules are tests.** The unpublished module `bpmn-to-code-architecture-tests` checks the compiled classes with ArchUnit: the layer dependencies above, the domain's import allow-list, that ports are interfaces, that a service implements exactly one inbound port and a plugin at most one, the constructor typing rule, the naming of each layer's classes, that each technology and output language of the outbound adapters stays in one place, and the import restriction for every module that calls core. Each rule comes with a planted violation it has to report.

The module map is in [Architecture](/contributing/architecture); the other quality gates are in the [contributing guide](/contributing/).

## Consequences

- A new engine or language is an outbound adapter; the domain and the callers do not change.
- The in-memory path is what makes the web application stateless and lets tests run the real pipeline without touching disk.
- Each use case costs a port, a service and a plugin. A new step of the generation pipeline belongs in the domain or behind a port; only a change to the order of the calls has to be made in the file-system and the in-memory service.
- The layer rule alone would let a service use an adapter directly. Only the constructor typing rule and review keep the ports meaningful.
- The hexagon is a convention of core. The plugin modules keep their classes flat under `adapter`, the web module has its own `routes`, `service` and `model` packages.
- ArchUnit reads bytecode, so the rules see Java and Kotlin alike and also uses without an import. What the compiler erases is out of reach: a type alias or an inlined constant is no dependency. `internal` is read from the Kotlin metadata.
- The domain knows some engine vocabulary: `ProcessEngine` carries the display name of each engine, and `missing-service-task-implementation` tells the user which engine attribute to set. This is accepted for one rule; a second one is the trigger to move the wording behind a port.

## Rejected alternatives

- **A DI framework.** Core's classes are copied into the plugin jars and its dependencies land on the user's build classpath ([record 1](001-product-surfaces-and-distribution.md)), so a container would be one more library there, for a handful of services with at most four collaborators each. Constructor defaults wire them in plain Kotlin.
- **A plain layered design without ports.** Engine parsing, code generation and the file system would be reachable from the domain, and the in-memory path would need conditionals inside the services instead of a second set of adapters.
- **Konsist, alone or next to ArchUnit.** It reads Kotlin sources, so the Maven Mojos stayed unchecked, and it only sees imports. The two rules on files that seemed to need sources work on the source file name in the bytecode.
