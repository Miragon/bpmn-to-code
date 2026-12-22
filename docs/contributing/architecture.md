# Architecture

Which module does what and how core is layered. The reasons are recorded in the [Architecture Decisions](./adr/); this page describes what is there.

## Modules

Gradle modules (`settings.gradle.kts`):

| Module | What it is | Published to |
|---|---|---|
| `bpmn-to-code-core` | Reads BPMN, validates, generates the Process API | Not published. Its classes are packed into the Gradle plugin, Maven plugin and testing jars; the web app and the command-line tool depend on it directly. |
| `bpmn-to-code-gradle` | Gradle plugin `io.miragon.bpmn-to-code-gradle` | Gradle Plugin Portal |
| `bpmn-to-code-maven` | Maven plugin `io.miragon:bpmn-to-code-maven` (mojos written in Java) | Maven Central |
| `bpmn-to-code-runtime` | Dependency-free types the generated Kotlin and Java code refers to, plus `ProcessPath` | Maven Central |
| `bpmn-to-code-testing` | `BpmnValidator`, the test library for validation rules | Maven Central |
| `bpmn-to-code-web` | Ktor server with a static frontend | Docker Hub (`miragon/bpmn-to-code-web`) |
| `bpmn-to-code-cli` | Command-line tool `bpmn-to-code` with the commands `generate-api` and `validate`; `./gradlew :bpmn-to-code-cli:cliArchive` packs it with a jlink runtime for the current platform | GitHub release assets, one zip per platform, and Homebrew `miragon/tap/bpmn-to-code` (experimental) |
| `bpmn-to-code-architecture-tests` | ArchUnit tests that enforce the rules on this page | Not published |
| `bpmn-to-code-benchmark` | Hand-run JMH comparison with a released version, see [Benchmarking](./benchmark) | Not published |

Outside the Gradle build:

| Folder | What it is |
|---|---|
| `bpmn-to-code-skills` | Claude Code plugin for users of bpmn-to-code, installed through the marketplace manifest in `.claude-plugin/` |
| `shared/bpmn` | The MiraVelo BPMN models every module tests against, see [Tests](./#tests) |
| `tools` | bpmnlint setup for those models |
| `packages/nuget` | The .NET tool `Miragon.BpmnToCode` (a C# launcher that starts the CLI jars on the installed Java), the C# runtime package `Miragon.BpmnToCode.Runtime` and the MSBuild integration `Miragon.BpmnToCode.MSBuild`, packed by `publish-to-nuget.yml`, and `BpmnToCode.Runtime.Tests`, which compiles generated C# against the runtime package |
| `packages/npm` | The npm package `@miragon/bpmn-to-code` with its launcher, which starts the CLI jars on the installed Java, and the TypeScript runtime package `@miragon/bpmn-to-code-runtime` with tests that type-check and run generated TypeScript against it, staged by `publish-to-npm.yml` |
| `docs` | This site |

How the four output languages reach the JVM, .NET and Node: [Languages and Ecosystems](./languages).

All published artifacts share one version, `projectVersion` in `gradle.properties`. Why core is embedded instead of published: [ADR 001](./adr/001-product-surfaces-and-distribution).

## Layers of core

Core is a hexagon under `io.miragon.bpmn`. `HexagonRules` allows exactly these dependencies:

| Package | Holds | May depend on |
|---|---|---|
| `domain` | Process model, validation rules, domain services | Kotlin, Java, kotlin-logging, itself |
| `application.port.inbound` | Use cases (`…UseCase`, `…Query`) | `domain` |
| `application.port.outbound` | Ports (`…Port`, `…Repository`) | `domain` |
| `application.service` | One `…Service` per inbound port | `domain`, both port packages, `adapter.outbound` |
| `adapter.outbound` | BPMN reading (`engine`), code generation (`codegen`), `filesystem` | `domain`, `application.port.outbound` |
| `adapter.inbound` | The `…Plugin` classes, one per use case | `domain`, `application.port.inbound`, `application.service` |

There is no dependency-injection framework, hence these further rules:

- A service or plugin takes its collaborators as constructor parameters typed as ports; the concrete implementation appears only as default value.
- A service implements exactly one inbound port and does not call another service. That is why the filesystem and the in-memory variant of a use case are two services; both hand the models to `BpmnValidationService` and the whole run to one port call, so they differ only in reading and writing.
- All ports are interfaces.
- Packages do not depend on each other in a cycle. The one exception is `BuiltInRules`, which lists the validation rules next to the interfaces they implement; both packages are public API.

The other modules see core only through `domain` and `adapter.inbound`. `ModuleRules` enforces that for the Gradle plugin, the Maven plugin, the web app, the command-line tool and the testing library. `domain` is also what users compile custom validation rules against, so changes there are public API changes ([ADR 011](./adr/011-compatibility-policy)).

Inside `adapter.outbound` each technology stays in one place (`TechnologyRules`):

- BPMN reading, code generation and the file system do not know each other, and neither do the output languages.
- Camunda's model types stay in `engine`, FreeMarker in `codegen.rendering`, `java.nio.file.Files` in `filesystem`.
- Every top-level declaration is `internal`.

`CodingRules` holds what applies to every module: a file declares one top-level type and nothing else beside it, tests are not disabled, only the command-line tool writes to the console, and every validation rule has a test of its name.

A rule lives in one of these objects as a `GuardedRule`: the ArchUnit rule, the modules it holds for, and a class under `src/violations` that breaks it. `ArchitectureTest` checks both, so a rule that no longer matches anything, for example after a package was renamed, fails instead of passing silently. A new rule therefore comes with its violation.

Why it looks like this: [ADR 002](./adr/002-hexagonal-core).

## Scripts of the web app

The page loads ES modules from `static/js` without a build step. `.oxlintrc.json` enforces their layers:

| Folder | Holds | May import |
|---|---|---|
| `main.js` | The wiring: which event leads to which call | everything |
| `backend.js` | The calls to the server | `model` |
| `view` | One class or function per part of the page, which owns its elements | `dom` |
| `model` | State and rules without access to the page or the server, tested in `src/test/js` | itself |
| `dom` | Helpers that know nothing about the app | itself |

Markup is built with the `html` tag of `dom/html.js`, which escapes every value, and written with its `render`. Oxlint rejects `innerHTML` anywhere else.
