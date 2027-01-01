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

- The notebook shows rows, the label column and the samples of each label of the selected dataset.
- Files without a test file are meant for clustering. To classify them, set *Training share* and the file is split in two.
- `iris.data`, `iris.test`, `adult-train.csv` and `adult-test.csv` are the same data with text. Use the numeric files: the
  labels of the two text `adult` files differ by a dot (`<=50K` and `<=50K.`).

## Partitioning strategies

The notebook explains every strategy and its parameters in **2 Data, Partition and scatter** and fills in values to start with.
The values below work for `iris_numeric.data` on 3 workers.

| Strategy | Parameters | What the nodes get |
|---|---|---|
| `uniform` | none | The same number of random samples |
| `separate-labels` | none; `labels` is optional and sets the labels of every node | One label per node |
| `most-of-one-plus-some` | `additionalClassesNumber` 2, `emptyWorkerFill` 1, `fillEmptyButPercent` 0.8, `additionalClassesPercent` 0.05 | Mostly one label and a little of the others |
| `unbalancedness` | `proportional` 1, `nodeThreshold` 1, `unbalancedness` 0.1 | One node has ten times more data than the others |
| `covariate-shift` | `attribute` 0, `shift` 0.3, `splits` 3, `method` 0 | Different ranges of attribute 0 |
| `concept-drift` | `drifts` 3, `discreteRanges` 40, `label` 77 | Label 77 with different attribute values |
| `concept-shift` | `shifts` 2, `label` 77 | Similar samples under different labels |
| `dense-and-outliers`, after uploading its jar | `densePercent` 0.7, *Distance function* euclidean | Typical samples and outliers on different nodes |

To compare many of them at once, use *Experiments*. It fills in the 11 partitionings of the thesis, and for the files above also the
attribute and the label the script uses.

Scatter test data as *Test data*: it is divided equally and needs no strategy. Values for the other datasets are in the function
`schedule` in [`dev_setup.py`](../dev_setup.py), one block per dataset.

## Algorithms

Choose the jar in **3 Algorithm**. The page shows what the selected algorithm does, its parameters and their values. The
notebook fills them in when you select the algorithm in **4 Run**; `groups` starts as the number of labels of your dataset.

| Type | Jars |
|---|---|
| clustering | `dkmeans.jar`, `lct.jar`, `aoptkm.jar`, `dbirch.jar` |
| clustering, for one worker | `k-means-weka.jar` |
| classification, needs test data on the nodes | `naive-bayes.jar`, `svm-2lvl.jar`, `dmeb.jar`, `dmeb-2.jar`, `random-classifier.jar` (baseline) |
| classification, for one worker | `svm-weka.jar` |

Without the notebook, `python3 dev_setup.py info alg` prints the same descriptions for uploaded jars.

## Own distance function

`equality-distance.jar`: upload it in **2 Data, Own strategies and distance functions**, choose *Send to instance*, then select
`equality` in **4 Run**. It only checks whether samples are equal, so results are poor. It shows how to add your own.
