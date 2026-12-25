# AGENTS.md

Instructions for coding agents that build this project.

## Project

- Name: **ghidrea**
- Repository: https://github.com/Julianv3534/ghidrea

REA is a command-line reverse-engineering agent (a CLI). Ghidrea is the user's own program. It copies Ghidra code and uses that copy as the base, then adds the REA update: REA stays the CLI/agent, added through the REA MCP, inside this Ghidra-based program.

## Upstreams

Ghidrea builds on these projects.

- Ghidra: https://github.com/nationalsecurityagency/ghidra
- REA: https://github.com/morluto/rea

Ghidra source is copied and used as the base of Ghidrea. REA stays the agent, reached through the REA MCP.

## Design spec

Read the approved MVP design spec before changing product behavior:

`docs/superpowers/specs/2026-12-22-ghidrea-mvp-design.md`

That spec is the source of truth for architecture, license facts, data flow, error handling, testing, and out-of-scope work. This file is the agent guide. If they disagree, follow the spec and update this file so they match.

## Architecture constraints

- Copy Ghidra code into this repository and use it as the base.
- Modify that Ghidra base with the REA update. Ghidrea is the user's own program.
- Do not ship a Ghidra extension.
- Do not replace Ghidra's UI with a separate shell.
- Keep Ghidra's existing windows, program views, and analysis UI as the application the user works in.
- Add the panel and the session-to-MCP bridge inside this Ghidra-based program.

## License

These are license facts to record. They are not legal advice.

- Ghidra is Apache License 2.0.
- Copying and modifying Ghidra is allowed.
- Distributing the modified program requires the license, retained copyright and NOTICE attributions, and notices on changed files.
- Apache 2.0 does not require publishing the user's own source.
- Bundled `GPL/` and `licenses/` components keep their own licenses.

When Ghidra source is copied into this repository, keep those distribution obligations in the tree: include the Apache 2.0 license, retain copyright and NOTICE attributions, mark changed files, and leave bundled `GPL/` and `licenses/` components under their own licenses.

## MVP scope

Build only the MVP until it works.

The MVP path:

1. The user opens a binary in Ghidrea. Ghidrea loads it as the open program.
2. The user starts a session from the Ghidrea panel. The panel starts one REA agent session against the program that is current in Ghidrea.
3. The session connects to the REA MCP server through the bridge.
4. The agent calls REA MCP tools.
5. Those tools read and annotate the program open in Ghidrea.
6. The panel shows the agent's replies and the analysis changes from successful tool calls.

MVP components:

- **Modified Ghidra program** — Ghidrea is the copied and modified Ghidra base with the REA update. The panel and the session bridge live inside that program.
- **Agent session panel** — starts and shows one REA agent session. Starts a session only when a program is open. Shows agent replies, analysis changes from successful REA MCP tool calls, and session and tool errors. Lets the user retry after a failure. Runs one REA agent session at a time. If a session is already running, the panel does not start a second session. The session is bound to the program that is current in Ghidrea when the session starts.
- **Session-to-MCP bridge** — connects the panel's REA session to the REA MCP server. The agent uses the bridge to call REA MCP tools. The panel displays session output and analysis results. The panel does not read or annotate the open program on its own.
- **REA MCP tools** — read tools inspect the open program. Annotate tools change the open program's analysis, and a successful annotation is visible in Ghidrea. The agent does not read or annotate the open program through a separate Ghidrea analysis API.

A successful annotate call is proven when the change appears as an annotation on the open program in Ghidrea.

## Error handling

Failures stay visible in the panel. Ghidrea remains usable. The UI does not claim that analysis changed when it did not.

**No program open.** If no program is open in Ghidrea, the panel says that no program is open and does not start an agent session. If the program bound to a running session is closed, the panel reports that no program is open and does not continue the session as if a program were still open.

**Missing or failed REA MCP.** If the REA MCP server is missing or the connection fails, the panel shows that error. Ghidrea stays usable for ordinary reverse-engineering work. The panel does not present a working agent session when the REA MCP cannot be reached.

**Failed tool call.** If an REA MCP tool call fails, the panel shows the failure in the session. The panel does not pretend the analysis changed. A failed call does not appear as a successful annotation.

**Retry.** After any of these failures, the user can retry from the panel:

- After opening a program, retry starting the session.
- After a missing or failed REA MCP, retry the connection and session start.
- After a failed tool call, retry that call from the panel.

## Testing

The MVP is proven when all of the following hold:

1. A binary is open in Ghidrea.
2. The Ghidrea panel starts an REA agent through the REA MCP.
3. A successful REA MCP tool call shows as an annotation on the open program.

Also check these cases:

- No program open: the panel says so and does not start an agent.
- REA MCP unavailable: the panel shows the error and Ghidrea remains usable.
- Failed tool call: the failure is shown in the session, and the analysis is not presented as changed.

## Out of scope

Later features are out of scope until the MVP works. That includes anything beyond the MVP panel, one REA session, the REA MCP bridge, and tool-driven read and annotate of the open program.

The MVP also excludes:

- Shipping a Ghidra extension.
- Replacing Ghidra's UI with a separate shell.
- Running more than one REA agent session at a time.

## Repository state and commands

Ghidra source is copied into this repository and used as the base. The REA
update lives in `Ghidra/Features/Ghidrea`. That module is a first-party
Feature module. It is not a Ghidra extension.

Build from the repository root with JDK 25:

```
./gradlew -I gradle/support/fetchDependencies.gradle
./gradlew prepdev
./gradlew buildGhidra
```

Run the Ghidrea module tests:

```
./gradlew :Ghidrea:test
```

Launch the built program with `ghidraRun` from `build/dist/`. The REA MCP
server is started from the panel through `rea mcp`, `rea-agents mcp`,
`npx -y rea-agents mcp`, or the command in `GHIDREA_REA_MCP`.
