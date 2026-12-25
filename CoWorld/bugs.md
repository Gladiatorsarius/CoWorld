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
