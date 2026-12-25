# Bug fixes

## Client file sync followed the wrong play listener

- **Bug:** Queued file-sync work from an old play connection could still target the new connection; an old disconnect could clear the new connection's attempt. A same-socket move back to configuration could also leave the old attempt open without a play disconnect callback.
- **Cause:** The bridge guarded replies with its tracked generation and sent through the client's ambient connection. It did not carry the originating play listener's identity through payload handling and retirement.
- **Fix:** Bind each attempt and its sends to the listener's original sender, retire only the matching play lifetime, and use the existing client tick to detect a lost or replaced listener.
- **Test:** Controlled client bridge tests cover two successive listeners sharing a session UUID, an old disconnect, queued work dropped at disconnect, and a play-to-configuration switch without a play disconnect callback. No live client or server run was performed.
