# Local setup

For a normal start follow the [main README](../../README.md). This page describes the details.

Coordinator app by default works with profile `instance-local-docker` using local docker creation for workers

Run it from `platform/` with `./gradlew :coordinator:bootRun`. The jar built with `./gradlew :coordinator:bootJar` also starts, but
uploaded jars do not load correctly there.

When the coordinator is killed, its worker containers can keep running. Remove the instances before stopping it, with
`python3 scripts/dev_setup.py clear` or *Destroy* in the notebook.

Currently, every uploaded or generated after running Coordinator app is located in system temporary path e.g. for unix
like systems: `/tmp/coordinator` but it can be changed
in [`application.yml`](./src/main/resources/application.yml) `paths.root` property. The coordinator empties it when it stops. Experiments are kept in `~/ddm-experiments`
(`paths.experiments`)

## Build sample artifacts

Execute `./scripts/buildAndCopySamples.sh`.

## Manual instance setup

Run Coordinator app with `instance-manual-setup` profile instead of `instance-local-docker` defined as default
in [`application.yml`](./src/main/resources/application.yml)

Run workers, e.g. using sample docker-compose file:

```bash
docker compose -f ./docker/master-2-nodes-sample-docker-compose.yml up -d
```

Send instance setup to the Coordinator app:


```
curl -X POST --location "http://localhost:7000/coordinator/command/instance/setup/manual" \
    -H "Content-Type: application/json" \
    -d '{
          "nodes": [
            {
              "address": "localhost",
              "agentPort": "10050",
              "cpu": 4,
              "memoryInGb": 2,
              "name": "new-master",
              "internalAddress": "platform-master-0",
              "internalAgentPort": "7100",
              "port": "10000",
              "type": "master"
            },
            {
              "address": "localhost",
              "agentPort": "10051",
              "cpu": 4,
              "memoryInGb": 2,
              "name": "new-worker-1",
              "internalAddress": "platform-worker-1",
              "internalAgentPort": "7100",
              "port": "10001",
              "type": "worker"
            },
            {
              "address": "localhost",
              "agentPort": "10052",
              "cpu": 4,
              "memoryInGb": 2,
              "name": "new-worker-2",
              "internalAddress": "platform-worker-2",
              "internalAgentPort": "7100",
              "port": "10002",
              "type": "worker"
            }
          ]
        }'
```

`internalAddress` and `internalAgentPort` are how the nodes reach each other. They default to `address` and
`agentPort`. `port` is required, but not used.

## Known gaps

- Sending an algorithm, data or distance function returns the fixed text `ok_process-id`, not an id to follow
- Uploaded jars do not load correctly when the coordinator runs as a fat jar
