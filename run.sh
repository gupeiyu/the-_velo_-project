#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
[ -f velo-app.jar ] || sh build.sh
exec java -Dfile.encoding=UTF-8 -cp 'velo-app.jar:lib/*' com.ebike.Main "$@"
