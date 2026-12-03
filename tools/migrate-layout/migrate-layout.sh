#!/bin/sh
# Rewrites the call sites of the old ewol layout API (expand / fill / gravity / Dimension2f ...) to the
# lot 3 model (grow / stretch / align / float logical pixels). The README is the header of MigrateLayout.java.
#
#   migrate-layout.sh --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE
#                     [--exclude SUFFIX...] [--keep-button-expand] [--dry-run] [--base DIR] [--batch N]
#
# The sources are attributed against the OLD API: FILE holds a ':' separated classpath with the classes of
# ewol before lot 3 (commit f98c1a6) and, for code that extends ege widgets, of ege before its migration, plus
# every dependency (`mvn -o -q dependency:build-classpath -Dmdep.outputFile=cp.txt` in the repository, then
# replace the ewol entry). To get those classes without touching ~/.m2:
#   git -C ewol worktree add /tmp/ewol-old f98c1a6 && (cd /tmp/ewol-old && MAVEN_OPTS=-Xmx1g lourd -c mvn -o -q compile)
# and use /tmp/ewol-old/target/classes. Each UNDECIDED site of the report is fixed by hand.
# Prefix with `lourd -c` on the shared workstation. selftest.sh checks the tool on two samples.
HERE=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
	JAVA="$JAVA_HOME/bin/java"
else
	JAVA=java
fi
exec "$JAVA" -Xmx512m -XX:+UseSerialGC "$HERE/MigrateLayout.java" "$@"
