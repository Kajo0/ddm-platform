# Samples

Datasets are in the repository. The jars are created by [`build-all.sh`](../../../build-all.sh), or by
[`buildAndCopySamples.sh`](../buildAndCopySamples.sh) alone.

Start with `iris_numeric.data`, strategy `uniform` and `dkmeans.jar`: it takes a few seconds.

## Datasets

What to enter in the notebook in **2 Data, Add a dataset**. The separator is always `,`. Columns are counted from 0. The id
column is under *More options*.

| File | Samples | Label column | Id column | Labels |
|---|---|---|---|---|
| `iris_numeric.data` | 150 | 4 | empty | 3: 77, 88, 99 |
| `iris_numeric.test` | 15 | 4 | empty | same |
| `shuttle-train.csv` | 43,500 | 1 | 0 | 7: 1 to 7, very uneven |
| `shuttle-test.csv` | 14,500 | 1 | 0 | same |
| `adult-train_numeric.csv` | 32,561 | 1 | 0 | 2: 0, 1 |
| `adult-test_numeric.csv` | 16,281 | 1 | 0 | same |
| `28_mnist_train.csv`, `28_fashion-mnist_train.csv` | 60,000 | 1 | 0 | 10: 0 to 9 |
| `28_mnist_test.csv`, `28_fashion-mnist_test.csv` | 10,000 | 1 | 0 | same |
| `cure-t1-2000n-2D_plus50k.csv` | 302,000 | 1 | 0 | 6: 0 to 5 |
| `diamond9_plus50k.csv` | 453,000 | 1 | 0 | 9: 0 to 8 |
| `synthetic-kdd-like-7g-100k_over.csv` | 99,995 | 1 | 0 | 7: 0 to 6 |
| `synthetic-kdd-like-12g-100k.csv` | 1,200,000 | 1 | 0 | 12: 0 to 11 |

- Files without a test file are meant for clustering. To classify them, set *Training share* and the file is split in two.
- `iris.data`, `iris.test`, `adult-train.csv` and `adult-test.csv` are the same data with text. Use the numeric files: the
  labels of the two text `adult` files differ by a dot (`<=50K` and `<=50K.`).

## Partitioning strategies

What to enter in **2 Data, Partition and scatter**. The values work for `iris_numeric.data` on 3 workers.

| Strategy | Parameters | What the nodes get |
|---|---|---|
| `uniform` | none | An equal, random share of every label |
| `separate-labels` | none | One label per node |
| `most-of-one-plus-some` | `additionalClassesNumber` 2, `emptyWorkerFill` 1, `fillEmptyButPercent` 0.8, `additionalClassesPercent` 0.05 | Mostly one label and a little of the others |
| `unbalancedness` | `proportional` 1, `nodeThreshold` 1, `unbalancedness` 0.1 | One node has ten times more data than the others |
| `covariate-shift` | `attribute` 0, `shift` 0.3, `splits` 3, `method` 0 | Different ranges of attribute 0 |
| `concept-drift` | `drifts` 3, `discreteRanges` 40, `label` 77 | Label 77 with different attribute values |
| `concept-shift` | `shifts` 2, `label` 77 | Similar samples under different labels |
| `dense-and-outliers`, after uploading its jar | *Strategy parameters* 0.7, *Distance function* euclidean | Typical samples and outliers on different nodes |

Scatter test data as *Test data*: it is divided equally and needs no strategy. Values for the other datasets are in the function
`schedule` in [`dev_setup.py`](../dev_setup.py), one block per dataset.

## Algorithms

Choose the jar in **3 Algorithm**. The notebook fills in the parameters when you select the algorithm in **4 Run**; change
`groups` to the number of labels of your dataset if needed.

| Jar | Type | Parameters |
|---|---|---|
| `dkmeans.jar` | clustering | `groups`, `iterations`, `init_kmeans_method`, `seed` |
| `lct.jar` | clustering | as `dkmeans`, and `b`: number of border sub-clusters checked for moving to another cluster |
| `aoptkm.jar` | clustering | as `dkmeans`, and `epsilon`: iterations stop when the error is below it. Optional, `true` or `false`: `noOneGroup` (at least 2 groups), `minKGroups` (at least `groups`), `exactKGroups` (not more than `groups`) |
| `dbirch.jar` | clustering | `groups`, `threshold` (smaller means more sub-clusters), `branching_factor`; `g_groups`, `g_threshold` for the global step |
| `k-means-weka.jar` | clustering, for one worker | as `dkmeans`, and `preCalcCentroids` |
| `naive-bayes.jar` | classification | none |
| `svm-2lvl.jar` | classification | `kernel`, `groups`, `knn_k`, `local_method_name`, `first_level_classification_result`, `use_local_classifier`, `init_kmeans_method`, `seed` |
| `dmeb.jar` | classification | `kernel`, `meb_clusters`, `init_kmeans_method`, `seed` |
| `dmeb-2.jar` | classification | as `dmeb`, and `knn_k`, `use_local_classifier` |
| `svm-weka.jar` | classification, for one worker | `kernel`, `seed` |
| `random-classifier.jar` | classification, baseline | none |

Classification needs test data on the nodes.

| Parameter | Values |
|---|---|
| `seed` | The same seed repeats a run, another one gives a new random start |
| `init_kmeans_method` | `k-means++` or `Random` |
| `kernel` | `rbf` or `linear` |
| `knn_k` | Number of neighbours used to choose the local model |
| `meb_clusters` | Number of local clusters; `-1` calculates it from the data size |
| `local_method_name` | `only_with_svs`, `just_random`, `centroids`, `centroids_per_class`, `convex_hull` |

## Own distance function

`equality-distance.jar`: upload it in **2 Data, Own strategies and distance functions**, choose *Send to instance*, then select
`equality` in **4 Run**. It only checks whether samples are equal, so results are poor. It shows how to add your own.
