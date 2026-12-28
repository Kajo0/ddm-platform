# Algorithm impl. - WEKA K-means

K-means implementation for the single node processing from the [WEKA](https://dl.acm.org/doi/abs/10.1145/507338.507355)
tool

## Parameters

`seed` decides the initial centroids; without it every run is random. Before December 2026 it was ignored and all runs
used Weka's default seed, 10. Use `seed=10` to repeat those results.

TODO: describe and impl. ::availableParameters method
in [Clusterer.java](./src/main/java/ddm/sample/Clusterer.java)
