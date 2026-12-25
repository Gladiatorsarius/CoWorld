# Bugs

## Release rule check rejected GitHub's unused review fields

- **Bug:** The release rule check rejected the intended pull-request rule before the version commit could land.
- **Cause:** GitHub includes an empty required-reviewers list and a disabled extra-approval setting in the rule response. The exact comparison treated their presence as extra review requirements.
- **Fix:** Accept only those two neutral values as equivalent to omitted fields. Keep rejecting configured reviewers, enabled extra approval, unknown rule parameters and mismatched safety rules.
- **Test:** Local release tests cover both rule responses with the neutral fields and verify rejection of active, malformed or unknown settings. No release was run.
