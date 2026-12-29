# Logging

CoWorld has two log levels, set by `log_level` in the server and client configs.

## Levels

- `normal` (default): only the most important events. It stays quiet so server owners can read it at a glance.
- `debug`: as much as possible. Meant for finding problems and for development.

Warnings and errors are always shown.

## One logger per module

Each module logs through its own logger: `CoWorldCommon`, `CoWorldClient` and `CoWorldServer`. The three loggers share one debug switch in `common`, set from both configs, so they cannot desync when the client and server run in one JVM. The component tag stays in the message.

## What goes at normal

Only events a server owner needs to know about, such as a handshake result or a new server being set up. Events that happen often, like handovers, are debug only. When unsure, ask the user.

## What goes at debug

Everything useful for understanding what happened and why: timings, state changes, decisions with their inputs.

## Rules

- Component messages start with a tag for their component, so logs can be filtered. The module loading line is identified by its logger name.
- Never log secrets or tokens at any level.
- Every log message is listed in loggingmessages.md, in the section of the level it is logged at. A message logged
  at two levels is listed once, in the loudest one's section.
- Add a new message to loggingmessages.md in the same change that adds it. `LoggingCatalogTest` reads the log calls in
  `src/main` and `src/client` and fails on a line that is missing from the catalog, a row nothing logs any more, a row
  filed under another level, a message listed twice, a message without a component tag, or a call that names a token,
  a secret or a key, so the catalog, the tags and the no-secrets rule cannot drift apart again.
