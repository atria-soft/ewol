#!/bin/sh
# Rewrites the sources written against the old Button text API to the one name of a widget's text:
# button.label(s) -> button.text(s), Button.createLabelButton(s) -> Button.create(s). The README is the header of
# MigrateText.java.
#
#   migrate-text.sh --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE
#                   [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
#
# The sources are attributed against the OLD API: FILE holds a ':' separated classpath with an ewol jar whose Button
# still has label(String) (any ewol before this change, for example the one still in ~/.m2 before the install of the
# new one: copy it aside first) and every dependency (`mvn -o -q dependency:build-classpath -Dmdep.outputFile=cp.txt`
# in the repository, then put the old ewol jar first).
# selftest.sh checks the tool on a hand-written sample.
HERE=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
	JAVA="$JAVA_HOME/bin/java"
else
	JAVA=java
fi
exec "$JAVA" -Xmx512m -XX:+UseSerialGC "$HERE/MigrateText.java" "$@"
