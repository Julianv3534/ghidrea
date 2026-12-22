# Ghidrea MVP Design

Date: 2026-12-22

Status: Approved

## Purpose

REA is a command-line reverse-engineering agent. Ghidrea is the user's own program. It copies Ghidra code and uses that copy as the base, then adds the REA update: REA stays the CLI/agent, added through the REA MCP, inside this Ghidra-based program.

The first deliverable is an MVP. Later features are out of scope for this spec.

This document is the MVP design spec. `AGENTS.md` is the guide for coding agents that build this project.

## Upstreams

Ghidrea builds on two upstream projects.

- Ghidra: https://github.com/nationalsecurityagency/ghidra
- REA: https://github.com/morluto/rea

Ghidra source is copied and used as the base of Ghidrea. REA stays the agent, reached through the REA MCP.

## Architecture

Ghidrea is a modified Ghidra. Ghidra code is copied and used as the base. The REA update is added inside that Ghidra-based program. REA is added as the agent through the REA MCP. Ghidrea does not ship a Ghidra extension.

Constraints for the MVP:

- Copy Ghidra code and use it as the base.
- Do not ship a Ghidra extension.
- Do not replace Ghidra's UI with a separate shell.
- Keep Ghidra's existing windows, program views, and analysis UI as the application the user works in.
- Add the REA update inside this Ghidra-based program.

Ghidrea is the product surface in the MVP. The user opens a binary in Ghidrea, then uses a Ghidrea panel in that same session to start and watch one REA agent session.

## License

These are license facts to record. They are not legal advice.

- Ghidra is Apache License 2.0.
- Copying and modifying Ghidra is allowed.
- Distributing the modified program requires the license, retained copyright and NOTICE attributions, and notices on changed files.
- Apache 2.0 does not require publishing the user's own source.
- Bundled `GPL/` and `licenses/` components keep their own licenses.

## Components

The MVP has four parts.

### Modified Ghidra program

Ghidrea is the modified Ghidra program. Ghidra code is copied into this project and used as the base. The REA update adds the panel and the session bridge inside that program. Ghidrea does not ship a Ghidra extension and does not launch a separate shell in place of Ghidra's UI.

### Agent session panel

The modified program adds one panel inside Ghidrea. The panel starts and shows one REA agent session.

The panel:

- Starts a session only when a program is open in Ghidrea.
- Shows the agent's replies.
- Shows analysis changes that result from successful REA MCP tool calls.
- Shows session and tool errors.
- Lets the user retry from the panel after a failure.

The MVP runs one REA agent session at a time. If a session is already running, the panel does not start a second session. The session is bound to the program that is current in Ghidrea when the session starts. The panel is the place that session is started, observed, and retried.

### Session-to-MCP bridge

The modified program includes a bridge from the panel's REA session to the REA MCP server. Starting a session connects that session to the REA MCP server through the bridge. The agent in that session uses the bridge to call REA MCP tools. The bridge is how the session reaches the program open in Ghidrea. The panel displays session output and analysis results. It does not read or annotate the open program on its own.

### REA MCP tools

REA MCP tools are how the agent reads and annotates the program open in Ghidrea.

- Read tools inspect the open program.
- Annotate tools change the open program's analysis, and a successful annotation is visible in Ghidrea.

The agent does not read or annotate the open program through a separate Ghidrea analysis API. Those actions go through REA MCP tools.

## Data flow

The MVP path is:

1. The user opens a binary in Ghidrea. Ghidrea loads it as the open program.
2. The user starts a session from the Ghidrea panel. The panel starts one REA session against the program that is current in Ghidrea.
3. The session connects to the REA MCP server through the bridge.
4. The agent calls REA MCP tools.
5. Those tools read and annotate the program open in Ghidrea.
6. The panel shows the agent's replies and the analysis changes from successful tool calls.

A successful annotate call is proven in the MVP when the change appears as an annotation on the open program in Ghidrea.

## Error handling

Failures stay visible in the panel. Ghidrea remains usable. The UI does not claim that analysis changed when it did not.

### No program open

If no program is open in Ghidrea, the panel says that no program is open and does not start an agent session. If the program bound to a running session is closed, the panel reports that no program is open and does not continue the session as if a program were still open.

### Missing or failed REA MCP

If the REA MCP server is missing or the connection fails, the panel shows that error. Ghidrea stays usable for ordinary reverse-engineering work. The panel does not present a working agent session when the REA MCP cannot be reached.

### Failed tool call

If an REA MCP tool call fails, the panel shows the failure in the session. The panel does not pretend the analysis changed. A failed call does not appear as a successful annotation.

### Retry

After any of these failures, the user can retry from the panel:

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

This spec covers the MVP only. Later product features are out of scope, including anything beyond the MVP panel, one REA session, the REA MCP bridge, and tool-driven read and annotate of the open program.

The MVP also excludes:

- Shipping a Ghidra extension.
- Replacing Ghidra's UI with a separate shell.
- Running more than one REA agent session at a time.
