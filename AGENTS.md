# AGENTS.md

Working agreement for AI coding agents in this repository. Read fully before changing anything.

## Project overview
CoWorld ("Client-Offloaded World") is a single Fabric mod for Minecraft 26.3. Its server and client sides work together to offload live chunk simulation from the server to players' PCs, so a small server can support many players. The real server keeps the authoritative stored world and coordinates chunk ownership. Players without the client side play like vanilla.

## Repository layout
- `CoWorld/`: the single Fabric mod project. One Gradle build, one `fabric.mod.json` (environment `*`), one jar. `src/main` holds common, server and client-shared code; `src/client` holds client-only code.
- The `gladiatorsarius.coworld.common` package holds the shared language both endpoints must agree on byte for byte: wire protocol, canonical chunk hash, execution manifests, shared types, config defaults. Shared behavior stays in the package that performs it.
- `docs/`: the system design. Entry point: `docs/coremodel.md`.
- `docs/folder-structure.md`: the full project tree with every planned class and its one-line purpose. Check it before adding files.

## Design docs are the contract
- If you are unsure about the docs or a user's question, ask instead of assuming.
- When asked to implement something, check the `docs/` folder. If it is covered there, follow the rules in the corresponding doc.
- If it is not in `docs/`, ask the developer whether a doc should be written for it.
- If your implementation has to differ from a doc, stop and ask the developer whether that is okay. If approved, update the doc in the same change. Code and docs must never drift apart.

## Performance first
- Performance is the top priority. CoWorld exists to offload simulation so small servers can host many players, so the server tick budget and the network cost of every change matter most.
- When two designs work, pick the one with the best runtime performance. Keep it as simple as that allows.
- Think about hot paths (per-tick and per-chunk code) before writing code, and avoid allocations and work there that the design does not need.

## Build and test
- Java 25. Build with `./gradlew build` inside `CoWorld/`.
- Testing: follow docs/testing.md.

## Commits, branches, pull requests
- Use Conventional Commits: `feat:`, `fix:`, `docs:`, etc. The PR title too.
- Never add your own `Co-authored-by` to a commit.
- Work in a local git clone, not the GitHub web editor.
- Default flow: new branch, push when ready, open a draft PR. The PR text states which manual or in-game checks remain. Never merge without the developer's explicit instruction.
- Fill every section of `.github/pull_request_template.md` in the PR description.
- When babysitting: call watch_pull_request and end your turn. T3 Code wakes you on checks, comments, or conflicts. Do not poll or sleep. Verify each bot finding against the source, fix real ones, dismiss false positives with a written reason. Stay quiet when nothing is new. Stop when the bots are green on the latest commit.

## Review your own work
Before calling a change done:
- Review your own diff critically, then run one review pass with subagents for bugs, performance and simplicity. Fix verified findings.
- Among equally fast implementations, prefer the simplest and minimize the lines you write.
- Performance fixes must include a measured before and after result.
- On coding tasks, share your plan and ask questions before writing code.

## Versioning
- Never touch the version. It is handled automatically.

## Logging

- Follow docs/logging.md.
- For every feature, first write a short logging plan: what to log at debug and what to log at normal. Then ask the user for feedback before implementing it.
- At debug, plan to log as much as possible.
- At normal, plan to log as little as possible, only the most important events. Do not assume. If unsure, always ask the user.
- Keep docs/loggingmessages.md up to date. Add every new log message in the same change.
- Never log secrets or tokens.

## Graphify code graph
- graphify-out/ (graph.json, graph.html, GRAPH_REPORT.md) is generated and committed by CI on every push.
- Query the graph before exploring code: graphify query "<question>" (also: explain, path, affected, god-nodes).
- Never edit graphify-out/ by hand; CI is the only publisher.
