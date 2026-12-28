#!/bin/bash

set -e
cd "$(dirname "$0")"

algorithms=(clustering/aoptkm clustering/dkmeans clustering/lct clustering/dbirch
            classification/dmeb classification/dmeb-2 classification/svm-2lvl classification/naive-bayes
            samples/k-means-weka samples/svm-weka samples/dense-and-outliers-strategy)
plain=(samples/random-classifier samples/equality-distance)

tasks=()
for a in "${algorithms[@]}"; do tasks+=(":algorithms:${a/\//:}:shadowJar"); done
for a in "${plain[@]}"; do tasks+=(":algorithms:${a/\//:}:jar"); done

../../gradlew -p ../.. "${tasks[@]}"

rm -f ./samples/*.jar
for a in "${algorithms[@]}"; do cp ../../algorithms/$a/build/libs/*-all.jar ./samples/${a#*/}.jar; done
for a in "${plain[@]}"; do cp ../../algorithms/$a/build/libs/*.jar ./samples/${a#*/}.jar; done

echo "OK"
