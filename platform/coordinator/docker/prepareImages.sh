#!/bin/bash
set -e
cd "$(dirname "$0")"

../../gradlew -p ../.. :node-agent:bootJar :app-runner-java:shadowJar

for role in master worker; do
  rm -rf "./$role/apps"
  mkdir -p "./$role/apps"
  cp ../../node-agent/build/libs/node-agent-0.0.1-SNAPSHOT.jar "./$role/apps/node-agent.jar"
  cp ../../app-runner-java/build/libs/app-runner-java-*-all.jar "./$role/apps/app-runner-java.jar"
  docker image build -t "ddm-platform-$role" "./$role"
done

echo "OK"
