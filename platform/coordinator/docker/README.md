# Worker images

```bash
./prepareImages.sh
```

It builds the node agent and the app runner, copies their jars into `master/apps` and `worker/apps`, and builds the images
`ddm-platform-master` and `ddm-platform-worker`. Run it again after changing `node-agent` or `app-runner-java`.
