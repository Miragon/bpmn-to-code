# 10. Compatibility and stability policy

## Context

Users compile against generated code, configure plugins in their build and write validation rules against the domain model. Each of these breaks when its counterpart changes. Without a written rule, every change starts the same discussion: is this breaking, and may it ship now?

## Decision

**One version for everything.** The Gradle plugin, the Maven plugin, the runtime library, the testing library, the web image, the CLI archives, the NuGet packages and the npm packages carry the same version. release-please manages a single version in `gradle.properties`, and every module reads it from there. The agent skills carry the same version in their `plugin.json` ([record 13](013-agent-skills.md)).

**The public contracts are:**

- the shape and names of the generated API ([record 6](006-generated-api-shape.md)),
- the public types of the runtime library and of the C# runtime package `Miragon.BpmnToCode.Runtime` ([record 8](008-runtime-library-and-process-paths.md)),
- the names and parameters of the plugin tasks and goals, the `BpmnToCode*` properties and targets of the MSBuild package, and the commands, flags and exit codes of the command-line tool ([record 12](012-command-line-tool.md)),
- the ids of the validation rules,
- core's `domain` package, for writing custom validation rules and for nothing else.

Everything else in core, including the inbound adapters, is internal and may change in any release.

**The build shows a change to the API of the JVM libraries.** `checkKotlinAbi` compares the runtime library, the testing library, the Gradle plugin and core's `domain` with a dump committed in `<module>/api`, so a pull request that changes one of these contracts also changes its dump.

**A published schema stays published.** The Process JSON was removed in 7.0, but its files name the schema `process-model/2.0.json`, so the documentation site keeps serving it.

**Stable surfaces break only in a major release.** A minor release adds; a patch release fixes.

**Experimental surfaces may break in a minor release.** A surface is experimental when the documentation or the code says so. Today that is the C# and TypeScript output with their packages, the build-time validation task and goal, and the command-line tool with its .NET tool and npm package. C# and TypeScript keep this status at least until their NuGet and npm packages are published. The word is "experimental" everywhere.

**Breaking changes ship without flags or compatibility layers.** A major release changes the output, and the migration guide in the [changelog](/changelog/) describes the way over. There is no option to keep the previous shape and no deprecated copy of a renamed type.

**One exception is on record.** 6.2.0 removed the `enableVariants` setting and the merged API it enabled, in a minor release ([record 5](005-one-api-per-file-deterministic-generation.md)). It is an exception, not a precedent.

**Generated code and runtime are used in the same version** ([record 8](008-runtime-library-and-process-paths.md)).

**JDK 21 is the floor.** All modules are compiled to Java 21 bytecode. A build needs JDK 21 or newer to run the plugins, and a project needs it to use the runtime library. Kotlin projects need Kotlin 2.3 or newer to read the published jars.

**The generator does not version generated APIs.** In-flight process instances of an older model are the application's concern; it keeps the constants it still needs by hand.

## Consequences

- "Is this breaking?" has an answer: does it change one of the listed contracts, and is that surface experimental?
- A change to a domain type is a breaking change for users with custom rules, even when no plugin user notices it.
- Renaming a validation rule id breaks build scripts that disable it.
- A user cannot take a fix for one artifact without moving all of them, and a release that changes only the web application still publishes every artifact.
- A project on a JDK older than 21 cannot use any part of the library.

## Rejected alternatives

- **File-based versioning of generated APIs.** A `useVersioning` setting once suffixed the API with `V<n>` and kept a counter in a properties file. It was removed: several versions of an API coexisted and usage spread across them, so there was no single source of truth; the counter file was written during builds and left working trees dirty in CI; the branching complicated generation; and hardly anybody used it.
- **Independent versions per artifact.** Generated code may use runtime types an older runtime lacks, and the Gradle plugin adds the runtime in its own version. A version matrix would have to be documented and tested for no benefit to users.
- **Compatibility layers for renamed types.** The move of the runtime to the `io.miragon` package shipped with deprecated copies under the old package for one major version. They were removed afterwards, and no later breaking change repeated the approach.
