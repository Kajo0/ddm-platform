# App runner for java execution

This project is responsible for algorithm execution in the workers run.
The app runner collects the times of loading, training etc. and the size of the models sent. They are held in [CentralDdmSummarizer.java](./src/main/java/pl/edu/pw/ddm/platform/runner/utils/CentralDdmSummarizer.java)
during execution

[CentralRunner.java](./src/main/java/pl/edu/pw/ddm/platform/runner/CentralRunner.java) runs global stages itself
and sends local stages to a worker process on every node, through the node agents.
