#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
mkdir -p build/classes build/test-classes
find src/main/java -name '*.java' > build/sources.txt
javac --release 17 -encoding UTF-8 -d build/classes @build/sources.txt
cp src/main/resources/* build/classes/
jar --create --file velo-app.jar --main-class com.ebike.Main -C build/classes .
if [ "${1:-}" = "--tests" ]; then
  find src/test/java -name '*.java' > build/test-sources.txt
  javac --release 17 -encoding UTF-8 -cp 'build/classes:lib/*' -d build/test-classes @build/test-sources.txt
  java -Dfile.encoding=UTF-8 -cp 'build/classes:build/test-classes:lib/*' com.ebike.UnitTests
fi
echo 'Build OK: velo-app.jar'
