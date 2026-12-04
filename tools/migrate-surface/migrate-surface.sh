#!/bin/sh
# Rewrites the sources written against the ewol of before lot 6 (commit e645574) to the new pieces: Select<T> and
# RadioGroup<T> (the value is the item, or the value of the radio checked; their old string methods renamed),
# EwolContext.show(window) for setWindows, Ewol.run(args, application) for run(application, args), and lists the sites of the frame tick of the ObjectManager (periodicCall,
# gone: widget.every or Ewol.every), notes the calls whose null argument now throws, and lists the old CHANGE events. The README is the header of MigrateSurface.java.
#
#   migrate-pieces.sh --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE
#                     [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
#
# The sources are attributed against the OLD API: FILE holds a ':' separated classpath with the classes of
# ewol before lot 6 (commit e645574) and, for code that extends ege widgets, of ege built against it, plus every
# dependency (`mvn -o -q dependency:build-classpath -Dmdep.outputFile=cp.txt` in the repository, then put the old
# ewol classes first). To get those classes without touching ~/.m2:
#   git -C ewol worktree add /tmp/ewol-old e645574 && (cd /tmp/ewol-old && MAVEN_OPTS=-Xmx1g lourd -c mvn -o -q compile)
# and use /tmp/ewol-old/target/classes. A repository that keeps generated fluent blocks runs tools/gen-fluent.py
# afterwards (a public subclass of Select gets them with the type). Each UNDECIDED site of the report is fixed by
# hand, each NOTE checked.
# Prefix with `lourd -c` on the shared workstation. selftest.sh checks the tool on a hand-written sample.
HERE=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
	JAVA="$JAVA_HOME/bin/java"
else
	JAVA=java
fi
exec "$JAVA" -Xmx512m -XX:+UseSerialGC "$HERE/MigrateSurface.java" "$@"
