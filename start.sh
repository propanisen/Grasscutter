#!/bin/sh
# Start the server from this directory. Needs Java 21 and a running MongoDB.
cd "$(dirname "$0")" || exit 1
exec java ${JAVA_OPTS:--Xms2g -Xmx6g} -jar grasscutter-7.2.0.jar "$@"
