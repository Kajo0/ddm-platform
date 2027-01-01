package pl.edu.pw.ddm.platform.algorithms.clustering.lct;

import java.util.Comparator;
import java.util.List;

import lombok.NoArgsConstructor;
import pl.edu.pw.ddm.platform.distfunc.EuclideanDistance;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ResultCollector;
import pl.edu.pw.ddm.platform.interfaces.data.SampleData;
import pl.edu.pw.ddm.platform.interfaces.data.SampleProvider;
import pl.edu.pw.ddm.platform.interfaces.mining.Clustering;

import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.SAMPLE_COUNT;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atLeast;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atMost;

@NoArgsConstructor
public class LightweightClusterer implements Clustering,
        AlgorithmConfig {

    private GModel model;
    private DistanceFunction distanceFunction;

    public LightweightClusterer(GModel model) {
        this.model = model;
    }

    @Override
    public void cluster(SampleProvider sampleProvider, ParamProvider paramProvider, ResultCollector resultCollector) {
        distanceFunction = paramProvider.distanceFunction();
        if (distanceFunction == null) {
            System.out.println("No distance function provided - using Euclidean as default.");
            distanceFunction = new EuclideanDistance();
        }

        sampleProvider.forEachRemaining(sample -> resultCollector.collect(sample.getId(), findClosest(sample)));
    }

    private String findClosest(SampleData sample) {
        return model.getClusters()
                .stream()
                .min(Comparator.comparingDouble(c -> distanceFunction.distance(sample.getNumericAttributes(), c.getCentroid())))
                .map(GModel.GlobalCluster::getLabel)
                .orElse(null);
    }

    @Override
    public String name() {
        return "LCT";
    }

    @Override
    public String description() {
        return "Runs K-means on every node, then merges the local clusters by their variance. The number of global "
                + "clusters follows from the data.";
    }

    @Override
    public boolean onlyNumerical() {
        return true;
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("groups", Integer.class, null,
                        "Number of groups to find on every node",
                        "3 - three groups")
                        .within(atLeast("1"), atMost(SAMPLE_COUNT))
                        .startWith(CustomParamDesc.LABEL_COUNT),
                CustomParamDesc.of("iterations", Integer.class, null, "Most K-means iterations allowed")
                        .within(atLeast("1"))
                        .startWith("20"),
                CustomParamDesc.of("init_kmeans_method", String.class, "Random",
                        "How K-means chooses its first centroids",
                        "k-means++ - spread over the data",
                        "Random - random samples",
                        "Canopy",
                        "Farthest first")
                        .onlyListed()
                        .startWith("k-means++"),
                CustomParamDesc.of("b", Integer.class, null,
                        "How many border sub-clusters of every global cluster are checked for moving to "
                                + "another one. Required")
                        .within(atLeast("0"))
                        .startWith("2"),
                CustomParamDesc.of("seed", Integer.class, null,
                        "The same seed repeats a run. Without it every run is different")
                        .startWith(CustomParamDesc.RANDOM_SEED)
        );
    }

    @Override
    public DdmPipeline pipeline() {
        return CentralDdmPipeline.builder()
                .local(LightweightLocalSiteProcessor.class)
                .global(LightweightAggregator.class)
                .lastLocal(LightweightLocalSiteProcessor.class);
    }

}
