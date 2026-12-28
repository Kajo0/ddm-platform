#!/bin/bash
set -e
cd "$(dirname "$0")"

./gradlew :model-interface:build :metrics:build :testing:interfaces-impl:build :strategies:build \
  :app-runner-java:build :node-agent:build :coordinator:build

./coordinator/scripts/buildAndCopySamples.sh
./coordinator/docker/prepareImages.sh

echo "OK"
