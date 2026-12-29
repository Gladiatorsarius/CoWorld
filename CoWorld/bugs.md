## The release job left every version unpublished

- **Bug:** Every release run that reached the publish job ended with `publish` failed, after the version bump had already landed on `main`. Six versions - `v0.190.1-alpha` through `v0.193.0-alpha` - have a tag and a complete draft release with its checked jar, and none of them is published. The run named one commit and stopped: `f0843d2d "build(gametest): move the game test build logic into buildSrc (#359)" carries no "Version description" section; the release body is only that section and is never filled in from the rest` (run 52480843017; run 52493123340 stops on `b3dcdd9c` the same way).
- **Cause:** `release_notes` refused the whole release when any commit in the range had no `Version description` section, and the section rarely reaches the commit: GitHub's default merge message keeps only the pull request title, and its default squash message lists the branch's commits instead of the pull request body. Every range since `v0.184.0-alpha` contains such a commit, so publishing could never succeed. The refusal came after `land` and `draft`, so each failure stranded a tag and a draft that nothing retried, and the next push planned another version on top.
- **Fix:** A commit with no section contributes its own summary line instead - its subject, or the pull request title a default merge message records on the first body line - and the job log names every commit that fell back; a commit that carries a section still contributes exactly that.
- **Test:** The release-app unit tests cover a section, a comment-only section, no section, a default merge message and an empty merge body; the two new cases fail against the previous code. The notes were rebuilt offline for the unpublished ranges and produce the subject-line body the published `v0.184.0-alpha` to `v0.190.0-alpha` releases already carry. No release run has exercised the change yet, and the six stuck drafts are not published by it: each still needs the documented resume dispatch, oldest first.

# Bugs

## A band capture crashed the server on a block entity with no collision box

- **Bug:** A live server died in the server tick loop with `java.lang.UnsupportedOperationException: No bounds for empty shape` at `VanillaBandFacts.blockEntity`, reached through `ResidentBorderBandCapture.captureFacts` -> `captureBand` -> `captureAtTickTail` -> `BorderBandCaptureDriver.tick` on `END_SERVER_TICK`. The log before it showed the capture working normally ("bands captured count=4 refused=0 queued=328"), so any band containing such a cell killed the whole server on the tick it was captured.
- **Cause:** A block entity can have no collision box at all, and a standing sign or a banner is the everyday case. The block-entity shape read asked that empty `VoxelShape` for `bounds()`, which throws instead of returning a box, and the read runs at the completed tick tail where nothing catches it.
- **Fix:** Encode the empty collision shape as the fact instead of asking it for bounds: `BlockEntityShape` carries the token `empty`, which is a different input from "no block entity", so a shape change still changes the summary. A moving piston is not treated specially: the shape token already is the whole identity input, so an empty shape is encoded like any other and the read is not refused. A piston carrying a solid block still gets that block's box, so only an empty carried shape reaches the empty token. A capture that throws now counts as a refusal and is logged once per boundary, side, exception class and mod frame, so an unreadable band refuses its boundary instead of taking the tick down.
- **Test:** Unit tests cover the empty-shape read on a real sign state, the throwing capture being consumed like a refusal, and the warn bookkeeping. A game test, `BandCaptureEmptyShapeGameTest`, drives the live capture over a seam holding a sign and asserts the band carries the empty token; it runs green in the game-test job. The remaining in-game check is a live re-run of the crash scenario itself, a real sign in a band during a real transfer. The evaluation side, `accept` -> `graph.update`, is still unguarded.

## Release rule check rejected GitHub's unused review fields

- **Bug:** The release rule check rejected the intended pull-request rule before the version commit could land.
- **Cause:** GitHub includes an empty required-reviewers list and a disabled extra-approval setting in the rule response. The exact comparison treated their presence as extra review requirements.
- **Fix:** Accept only those two neutral values as equivalent to omitted fields. Keep rejecting configured reviewers, enabled extra approval, unknown rule parameters and mismatched safety rules.
- **Test:** Local release tests cover both rule responses with the neutral fields and verify rejection of active, malformed or unknown settings. No release was run.

## Snapshot preflight accepted the wrong transfer scope

- **Bug:** Individually valid chunks could pass preflight even if the snapshot omitted a chunk in the required transfer unit, substituted another chunk, or included a chunk from a different dimension.
- **Cause:** The validator checked the supplied chunks and their shared counter without comparing them against an independently declared expected unit.
- **Fix:** Require one expected dimension and exact chunk membership before checking envelopes and the shared counter. This is validation only, not installation or ownership.
- **Test:** The transfer tests cover a complete two-chunk unit, missing, substituted and extra members, a wrong dimension and mismatched counters. In-game handover is not exercised.

## Client file sync followed the wrong play listener

- **Bug:** Queued file-sync work from an old play connection could still target the new connection; an old disconnect could clear the new connection's attempt. A same-socket move back to configuration could also leave the old attempt open without a play disconnect callback.
- **Cause:** The bridge guarded replies with its tracked generation and sent through the client's ambient connection. It did not carry the originating play listener's identity through payload handling and retirement.
- **Fix:** Bind each attempt and its sends to the listener's original sender, retire only the matching play lifetime, and use the existing client tick to detect a lost or replaced listener.
- **Test:** Controlled client bridge tests cover two successive listeners sharing a session UUID, an old disconnect, queued work dropped at disconnect, and a play-to-configuration switch without a play disconnect callback. No live client or server run was performed.
