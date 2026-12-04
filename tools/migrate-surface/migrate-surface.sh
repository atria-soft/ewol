#!/bin/sh
# Rewrites the sources written against the ewol of before lot 7 (commit 30142ba) to its public surface: the renames
# of the "Widget (common)", "Containers and children" and "context" tables of doc/API_CONVENTIONS.md (requestFocus,
# requestRedraw, requestLayout, measure / onLayout, dispose, findById / id, content / add / insert / remove / clear /
# getChildren...), the subWidget fields read from a subclass, and the internals that became protected. What it
# cannot decide is left as it is and listed as UNDECIDED in the report. The README is the header of MigrateSurface.java.
#
#   migrate-surface.sh --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE
#                      [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N] [--bridge]
#
# The sources are attributed against the OLD API: FILE holds a ':' separated classpath with the classes of
# ewol before lot 7 (commit 30142ba) and, for code that extends ege widgets, of ege built against it, plus every
# dependency (`mvn -o -q dependency:build-classpath -Dmdep.outputFile=cp.txt` in the repository, then put the old
# ewol classes first). To get those classes without touching ~/.m2:
#   git -C ewol worktree add /tmp/ewol-old 30142ba && (cd /tmp/ewol-old && MAVEN_OPTS=-Xmx1g lourd -c mvn -o -q compile)
# and use /tmp/ewol-old/target/classes. --bridge is for ewol itself (its tests, its packages other than widget).
# A repository that keeps generated fluent blocks runs tools/gen-fluent.py afterwards. Each UNDECIDED site of the
# report is fixed by hand.
# Prefix with `lourd -c` on the shared workstation. selftest.sh checks the tool on a hand-written sample.
HERE=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
	JAVA="$JAVA_HOME/bin/java"
else
	JAVA=java
fi
exec "$JAVA" -Xmx512m -XX:+UseSerialGC "$HERE/MigrateSurface.java" "$@"
