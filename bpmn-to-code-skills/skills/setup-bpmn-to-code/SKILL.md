---
name: setup-bpmn-to-code
disable-model-invocation: true
description: "Sets up bpmn-to-code in an existing project with the Gradle plugin, the Maven plugin or the CLI, so the build generates a type-safe Process API from the BPMN models, with an optional GitHub Actions check that the committed API is up to date. Use when adding bpmn-to-code or BPMN code generation to a project, or a CI check for a stale generated API."
argument-hint: "[gradle|maven|cli]"
allowed-tools: Read, Write, Edit, Glob, Grep, Bash(./gradlew *), Bash(mvn *), Bash(./mvnw *), Bash(bpmn-to-code *)
---

# Skill: setup-bpmn-to-code

Configure bpmn-to-code once per project. The build-tool specifics live in `references/`; read only the one that matches.

## IMPORTANT

- Show a draft of every change and wait for confirmation before editing.
- Never overwrite an existing bpmn-to-code configuration without asking. If one exists, offer to fix it instead, including a missing CI drift check.
- Use one version for every bpmn-to-code artifact (plugin, runtime, testing).
- Never edit generated files. They are rewritten on every run.

## Step 1: Detect the stack

1. **Build tool**, by the first match in the project root (or `$ARGUMENTS`):

   | Found | Resource |
   |---|---|
   | `build.gradle.kts` or `build.gradle` | [references/gradle.md](references/gradle.md) |
   | `pom.xml` | [references/maven.md](references/maven.md) |
   | a `*.csproj` | [references/dotnet.md](references/dotnet.md) |
   | neither, or a `package.json` | [references/cli.md](references/cli.md) |

   In a multi-module build, ask which module holds the BPMN files and set it up there.

2. **BPMN files:** Glob `**/*.bpmn`, excluding `build/`, `target/` and `node_modules/`. Derive `filePattern` from their common directory.
3. **Engine**, from the namespace the BPMN files use, not from the engine name:

   | Namespace in the BPMN files | `processEngine` | Typical engines |
   |---|---|---|
   | `xmlns:zeebe` | `ZEEBE` | Camunda 8 |
   | `xmlns:camunda` | `CAMUNDA_7` | Camunda 7, CIB seven, Fluxnova, Operaton models kept in the Camunda namespace |
   | `xmlns:operaton` | `OPERATON` | Operaton |

   If files use different namespaces, one task or execution per group is needed (see the resource).
4. **Output language:** `src/main/kotlin` → `KOTLIN`, `src/main/java` only → `JAVA`, a `*.csproj` → `CSHARP` (experimental), a `package.json` with TypeScript sources → `TYPESCRIPT` (experimental). The NuGet and npm packages are not published yet; tell the user before setting up either.
5. **Package:** suggest `<base package>.adapter.process` (or `.process` if the project has no `adapter` package). Look up the base package from existing sources.
6. **CI:** a `.github/workflows/` folder means GitHub Actions. Note the workflows that already run on pull requests.

## Step 2: Ask what is left

Ask only for what Step 1 could not settle, with the detected value as the default:

- Package of the generated code.
- **Where the generated code goes:**
  - **committed in the source folder** (`src/main/<lang>`, for .NET a folder like `Generated/`): visible in reviews, needs a CI drift check.
  - **in the build directory** (for .NET `obj/`): never committed, always fresh.
- Whether to add the **model validation test** with `bpmn-to-code-testing` (recommended). For .NET, offer the `BpmnToCodeValidate` target from [references/dotnet.md](references/dotnet.md) instead.
- With committed code and GitHub Actions: whether to add the **CI drift check** (recommended).

## Step 3: Look up the version

Read `<release>` from `https://repo1.maven.org/maven2/io/miragon/bpmn-to-code-runtime/maven-metadata.xml`. All artifacts and the CLI share that version.

## Step 4: Draft, confirm, apply

Read the matching resource and build the draft from it:

1. the plugin or CLI call
2. the runtime dependency where the resource says it is needed
3. the hook into the build
4. the testing dependency and the test, if wanted
5. the drift check from [references/github-actions.md](references/github-actions.md), if wanted

Show the draft and ask: *"Apply these changes? (yes / edit / cancel)"*. Then apply them.

## Step 5: Verify

1. Run the generation command from the resource.
2. List the generated files: `<Process>ProcessApi`, `ServiceTasks`, `Messages`, `ProcessVariables`, …
3. Run the model validation test if one was added.
4. If the drift check was added, tell the user it passes only once the generated files are committed.

If generation fails, read the reported rule violation and point to the element id. Do not disable rules to make it pass.

## Step 6: Point to the next step

- Hardcoded element ids, task types or message names in the code: `/migrate-to-bpmn-to-code-apis`.
- New engine glue:
  - `/create-worker` for a service task
  - `/create-process-adapter` for a start, message, signal or user task call
- Generated code committed in a project without GitHub Actions: recommend a CI job that regenerates and fails on `git status --porcelain`, see https://miragon.github.io/bpmn-to-code/guide/verify-in-ci.
