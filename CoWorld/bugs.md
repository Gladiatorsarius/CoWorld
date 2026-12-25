# Bugs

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
