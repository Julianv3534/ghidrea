# Ghidrea MVP Design

Date: 2026-12-22

Status: Approved

## Purpose

REA is a command-line reverse-engineering agent. Ghidrea makes that agent usable as an IDE by keeping Ghidra as the main application and adding REA as the agent through the REA MCP.

The first deliverable is an MVP. Later features are out of scope for this spec.

This document is the MVP design spec only. It does not include `AGENTS.md`, project scaffolding, or feature implementation. When `AGENTS.md` is written later, its audience is coding agents that build this project.

## Upstreams

Ghidrea builds on two upstream projects. It uses them; it does not replace them.

- Ghidra: https://github.com/nationalsecurityagency/ghidra
- REA: https://github.com/morluto/rea

Ghidra is the reverse-engineering application the user already works in. REA is the agent, reached through the REA MCP.

## Architecture

Ghidra is the base. Ghidrea is a Ghidra extension. REA is added as the agent through the REA MCP.

Constraints for the MVP:

- Do not fork Ghidra.
- Do not replace Ghidra's UI with a separate shell.
- Keep Ghidra's existing windows, program views, and analysis UI as the application the user works in.
- Add Ghidrea as an extension that lives inside that Ghidra UI.

The extension is the only Ghidrea product surface in the MVP. The user opens a binary in Ghidra, then uses a Ghidrea panel in that same Ghidra session to start and watch one REA agent session.

## Components

The MVP has four parts.

### Ghidra extension

Ghidrea ships a Ghidra extension. Installing that extension is how Ghidrea is added to Ghidra. The extension registers the panel and the session bridge. It does not ship a forked Ghidra build and does not launch a separate Ghidrea application.

### Agent session panel

The extension adds one panel inside Ghidra. The panel starts and shows one REA agent session.

The panel:

- Starts a session only when a program is open in Ghidra.
- Shows the agent's replies.
- Shows analysis changes that result from successful REA MCP tool calls.
- Shows session and tool errors.
- Lets the user retry from the panel after a failure.

The MVP runs one REA agent session at a time. If a session is already running, the panel does not start a second session. The session is bound to the program that is current in Ghidra when the session starts. The panel is the place that session is started, observed, and retried.

### Session-to-MCP bridge

The extension includes a bridge from the panel's REA session to the REA MCP server. Starting a session connects that session to the REA MCP server through the bridge. The agent in that session uses the bridge to call REA MCP tools. The bridge is how the session reaches the program open in Ghidra. The panel displays session output and analysis results. It does not read or annotate the open program on its own.

### REA MCP tools

REA MCP tools are how the agent reads and annotates the program open in Ghidra.

- Read tools inspect the open program.
- Annotate tools change the open program's analysis, and a successful annotation is visible in Ghidra.

The agent does not read or annotate the open program through a separate Ghidrea analysis API. Those actions go through REA MCP tools.

## Data flow

The MVP path is:

1. The user opens a binary in Ghidra. Ghidra loads it as the open program.
2. The user starts a session from the Ghidrea panel. The panel starts one REA session against the program that is current in Ghidra.
3. The session connects to the REA MCP server through the bridge.
4. The agent calls REA MCP tools.
5. Those tools read and annotate the program open in Ghidra.
6. The panel shows the agent's replies and the analysis changes from successful tool calls.

A successful annotate call is proven in the MVP when the change appears as an annotation on the open program in Ghidra.

## Error handling

Failures stay visible in the panel. Ghidra remains usable. The UI does not claim that analysis changed when it did not.

### No program open

If no program is open in Ghidra, the panel says that no program is open and does not start an agent session. If the program bound to a running session is closed, the panel reports that no program is open and does not continue the session as if a program were still open.

### Missing or failed REA MCP

If the REA MCP server is missing or the connection fails, the panel shows that error. Ghidra stays usable for ordinary reverse-engineering work. The panel does not present a working agent session when the REA MCP cannot be reached.

### Failed tool call

If an REA MCP tool call fails, the panel shows the failure in the session. The panel does not pretend the analysis changed. A failed call does not appear as a successful annotation.

### Retry

After any of these failures, the user can retry from the panel:

- After opening a program, retry starting the session.
- After a missing or failed REA MCP, retry the connection and session start.
- After a failed tool call, retry that call from the panel.

## Testing

The MVP is proven when all of the following hold:

1. A binary is open in Ghidra.
2. The Ghidrea panel starts an REA agent through the REA MCP.
3. A successful REA MCP tool call shows as an annotation on the open program.

Also check these cases:

- No program open: the panel says so and does not start an agent.
- REA MCP unavailable: the panel shows the error and Ghidra remains usable.
- Failed tool call: the failure is shown in the session, and the analysis is not presented as changed.

## Out of scope

This spec covers the MVP only. Later product features are out of scope, including anything beyond the MVP panel, one REA session, the REA MCP bridge, and tool-driven read and annotate of the open program.

The MVP also excludes:

- Forking Ghidra.
- Replacing Ghidra's UI with a separate shell.
- Running more than one REA agent session at a time.

This design-spec task writes only this document. It does not write `AGENTS.md`, scaffold the IDE, or implement features.
