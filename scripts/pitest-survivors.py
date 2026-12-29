"""Print every pitest mutant that survived or was never covered, one line each.

The mutation job uploads the report as an artifact, but a failing run's log said only that the
score was below the threshold. This reads the XML report the build already writes and prints a
line per mutant with its class, method, line and mutator, so a failure names what to fix.
"""

import sys
import xml.etree.ElementTree as ET

WANTED = ("SURVIVED", "NO_COVERAGE")


def main(path):
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError) as failure:
        print("no pitest report at %s: %s" % (path, failure))
        return 0
    rows = []
    for mutation in root.iter("mutation"):
        status = mutation.get("status")
        if status not in WANTED:
            continue
        rows.append(
            "%s %s.%s:%s %s"
            % (
                status,
                mutation.findtext("mutatedClass"),
                mutation.findtext("mutatedMethod"),
                mutation.findtext("lineNumber"),
                mutation.findtext("mutator"),
            )
        )
    for row in rows:
        print("::error::" + row)
    print("::notice::%d mutants survived or were never covered" % len(rows))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "build/reports/pitest/mutations.xml"))
