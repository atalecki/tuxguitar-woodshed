#!/bin/bash
# Presses the buttons of Audio Device and its calibration in the running app, on simulated devices: exit code 0 when all
# checks pass. A button no check pressed is a failure. Windows (Git Bash); mvn and a JDK on PATH.
#
#   run.sh             builds the app, then checks it
#   run.sh <app dir>   checks that build of the app; the test classes of TuxGuitar-audio are those last compiled
#
# It runs a copy of the app with a profile of its own, both removed after: your settings and audio devices are left alone.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd -W)"
root="$(cd "$here/../../.." && pwd -W)"
build="$root/desktop/build-scripts/tuxguitar-windows-swt-x86_64"
tests="$root/common/TuxGuitar-audio/target/test-classes"

if [ $# -eq 0 ]; then
	(cd "$build" && mvn -q -DskipTests verify)
	set -- "$build/target/tuxguitar-9.99-SNAPSHOT-windows-swt-x86_64"
fi
# classes VS Code compiled from code that did not compile
if grep -rl "Unresolved compilation" --include=*.class "$root/common/TuxGuitar-audio/target" "$root/desktop/TuxGuitar-audio-ui/target"; then
	echo "These classes come from code that did not compile: delete them and build again." >&2
	exit 1
fi

work="$(cygpath -m "$(mktemp -d)")"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{launch,checks,natives,home/config,home/tmp}
cp -r "$1" "$work/app"
javac -nowarn -d "$work/launch" -cp "$work/app/lib/*" "$here"/launch/*.java
javac -nowarn -d "$work/checks" -cp "$work/app/lib/*;$work/app/share/plugins/*;$tests" "$here"/checks/app/tuxguitar/audio/*.java
cd "$work/app"
# no native audio (an empty folder); java.io.tmpdir holds the lock of the one running TuxGuitar
status=0
timeout 120 java -cp "lib/*;share;dist;$work/launch" -Dtuxguitar.home.path=. -Dtuxguitar.share.path=share -Djava.library.path=lib \
	-Duser.language=en -Duser.home="$work/home" -Dtuxguitar.config.path="$work/home/config" -Djava.io.tmpdir="$work/home/tmp" \
	-Dtuxguitar.audio.native.path="$work/natives" LaunchChecks "$tests" "$work/checks" || status=$?
cd "$here"
exit $status
