#!/bin/bash
set -e
cd "$(dirname "$0")"

./gradlew :model-interface:build :metrics:build :testing:interfaces-impl:build :strategies:build \
  :app-runner-java:build :node-agent:build :coordinator:build

./coordinator/scripts/buildAndCopySamples.sh
./coordinator/docker/prepareImages.sh

echo
echo "Built. Files for the notebook and the script are in:"
echo "  $PWD/coordinator/scripts/samples"
(cd coordinator/scripts/samples && ls *.jar | sed 's/^/    /')
echo "Which file to use where: coordinator/scripts/samples/README.md"
echo "Next: ./gradlew :coordinator:bootRun"
