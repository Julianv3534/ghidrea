# Ghidrea

Ghidrea is a Ghidra-based reverse-engineering program. It copies Ghidra and
uses that copy as the base, then adds REA as the agent through the REA MCP.

The user opens a binary in Ghidrea, starts one REA session from the REA
Session panel, and the agent reads and annotates the program that is open
in Ghidrea.

## Requirements

- JDK 25 64-bit
- Gradle 9.1.0+ (or the included Gradle wrapper)
- Node.js, to run the REA MCP server (`rea mcp`, `rea-agents mcp`, or `npx -y rea-agents mcp`)
- Python 3.9 to 3.15, GCC or Clang, and make, matching the Ghidra build

REA can also be selected with `GHIDREA_REA_MCP`, for example
`GHIDREA_REA_MCP="npx -y rea-agents mcp"`.

## Build

From the repository root:

```
./gradlew -I gradle/support/fetchDependencies.gradle
./gradlew prepdev
./gradlew buildGhidra
```

The development build is written under `build/dist/`.

## Run

Launch the built program with `ghidraRun` from the distribution, the same
way Ghidra is launched. Open a binary, then use the **REA Session** panel.

1. If no program is open, the panel says so and does not start a session.
2. Start session connects to the REA MCP server through the session bridge.
3. The session connects to the REA MCP server. Stock REA MCP analyzes a
   binary in a separate headless Ghidra, so after that connection succeeds
   the program read and annotate tools run against the program open in
   Ghidrea. A successful annotation appears on that program.
4. Failures stay in the panel. Retry is available after a missing REA MCP
   connection or a failed tool call.

Ghidrea keeps Ghidra's windows, program views, and analysis UI. The panel
and the bridge live inside this program. This repository does not ship a
Ghidra extension.

## Tests

```
./gradlew :Ghidrea:test
```

## License

Ghidra is Apache License 2.0. This tree keeps the Apache 2.0 license,
Ghidra copyright and NOTICE attributions, and notices on changed files.
Bundled `GPL/` and `licenses/` components keep their own licenses.
