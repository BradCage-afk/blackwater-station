#!/bin/sh
# Builds the game and runs it in the background, so it keeps going after you log out.
cd "$(dirname "$0")" || exit 1
[ -d "$HOME/.local/opt/jdk-21" ] && export JAVA_HOME="$HOME/.local/opt/jdk-21"
./stop.sh
./mvnw -q -DskipTests clean package || exit 1
setsid nohup "${JAVA_HOME:+$JAVA_HOME/bin/}java" -jar target/blackwater-station-0.1.0.jar > server.log 2>&1 < /dev/null &
echo $! > server.pid
i=0
while [ $i -lt 60 ]; do
  grep -q 'Started Blackwater' server.log && echo "Running at http://localhost:8080" && exit 0
  kill -0 "$(cat server.pid)" 2>/dev/null || break
  i=$((i + 1)); sleep 1
done
echo "It did not start:"; tail -5 server.log; exit 1
