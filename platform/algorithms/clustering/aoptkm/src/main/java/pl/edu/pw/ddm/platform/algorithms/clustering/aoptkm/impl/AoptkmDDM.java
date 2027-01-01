package pl.edu.pw.ddm.platform.algorithms.clustering.aoptkm.impl;

import pl.edu.pw.ddm.platform.algorithms.clustering.aoptkm.AutoOpticsKm;
import pl.edu.pw.ddm.platform.algorithms.clustering.aoptkm.utils.point.ObjectPoint;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.algorithm.GlobalProcessor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.LocalProcessor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.data.Data;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ResultCollector;
import pl.edu.pw.ddm.platform.interfaces.data.SampleProvider;
import pl.edu.pw.ddm.platform.interfaces.mining.Clustering;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.SAMPLE_COUNT;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.above;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atLeast;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atMost;

public class AoptkmDDM implements LocalProcessor<LModel, GModel, AoptkmDDM>,
        GlobalProcessor<LModel, GModel>,
        pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalProcessor<LModel>,
        pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalProcessor<LModel, GModel>,
        pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalUpdater<LModel, GModel, AoptkmDDM>,
        pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig,
        Clustering {

    private List<ObjectPoint> globalCentroids;

    @Override
    public LModel processLocal(DataProvider dataProvider, ParamProvider paramProvider) {
        AutoOpticsKm algorithm = new AutoOpticsKm(paramProvider);
        List<ObjectPoint> pts = toObjectPoints(dataProvider.training());
        boolean wekaInit = dataProvider.getDataDescription()
                .hasOnlyNumericAttributes()
                && paramProvider.provide("init_kmeans_method") != null;
        System.out.println("  [[FUTURE LOG]] Decided to wekaInit?: " + wekaInit);
        return algorithm.localClustering("dummy", pts, wekaInit, paramProvider);
    }

    @Override
    public AoptkmDDM updateLocal(LModel localModel, GModel globalModel, DataProvider dataProvider, ParamProvider paramProvider) {
        globalCentroids = globalModel.getCentroids();
        return this;
    }

    @Override
    public GModel processGlobal(Collection<LModel> localModels, ParamProvider paramProvider) {
        AutoOpticsKm algorithm = new AutoOpticsKm(paramProvider);
        return localModels.stream()
                .collect(Collectors.collectingAndThen(Collectors.toList(), algorithm::globalClustering));
    }

    @Override
    public void cluster(SampleProvider sampleProvider, ParamProvider paramProvider, ResultCollector resultCollector) {
        AutoOpticsKm algorithm = new AutoOpticsKm(paramProvider);
        List<ObjectPoint> pts = toObjectPoints(sampleProvider.all());
        algorithm.updateLocalClustering(pts, globalCentroids)
                .forEach(kmeansCluster -> kmeansCluster.cluster.forEach(obj -> resultCollector.collect(String.valueOf(obj.index), String.valueOf(kmeansCluster.centroid.clusterId))));
    }

    private List<ObjectPoint> toObjectPoints(Collection<? extends Data> data) {
        return data.stream()
                .map(d -> new ObjectPoint(toObjectAttributes(d.getNumericAttributes()), (int) Double.parseDouble(d.getId())))
                .collect(Collectors.toList());
    }

    private Object[] toObjectAttributes(double[] numericAttributes) {
        return Arrays.stream(numericAttributes)
                .boxed()
                .toArray();
    }

    @Override
    public String name() {
        return "Opt-DKM";
    }

    @Override
    public String description() {
        return "Runs K-means on every node, then groups the centroids by density with OPTICS. The number of global "
                + "groups follows from the data, unless limited by the parameters.";
    }

    @Override
    public boolean onlyNumerical() {
        return true;
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("groups", Integer.class, "2",
                        "Number of groups to find on every node",
                        "3 - three groups")
                        .within(atLeast("1"), atMost(SAMPLE_COUNT))
                        .startWith(CustomParamDesc.LABEL_COUNT),
                CustomParamDesc.of("iterations", Integer.class, "10", "Most K-means iterations allowed")
                        .within(atLeast("1"))
                        .startWith("20"),
                CustomParamDesc.of("epsilon", Double.class, "0.1",
                        "K-means stops when its error is below this value",
                        "0.002 - more exact, slower")
                        .within(atLeast("0"))
                        .startWith("0.002"),
                CustomParamDesc.of("init_kmeans_method", String.class, null,
                        "How K-means chooses its first centroids. Without it the algorithm uses its own "
                                + "method",
                        "k-means++ - spread over the data",
                        "Random - random samples",
                        "Canopy",
                        "Farthest first")
                        .onlyListed()
                        .startWith("k-means++"),
                CustomParamDesc.of("seed", Integer.class, null,
                        "The same seed repeats a run. Without it every run is different")
                        .startWith(CustomParamDesc.RANDOM_SEED),
                CustomParamDesc.of("noOneGroup", Boolean.class, "false", "Try to find at least 2 global groups"),
                CustomParamDesc.of("minKGroups", Boolean.class, "false",
                        "Try to find at least as many global groups as in groups"),
                CustomParamDesc.of("exactKGroups", Boolean.class, "false",
                        "Merge the closest global groups until there are not more than in groups"),
                CustomParamDesc.of("increaseModel", Double.class, null,
                        "Share of the samples nearest to each centroid that is also sent to the global step",
                        "0.1 - 10% of the samples")
                        .within(above("0"), atMost("1"))
        );
    }

    @Override
    public DdmPipeline pipeline() {
        return CentralDdmPipeline.builder()
                .local(this.getClass())
                .global(this.getClass())
                .lastLocal(this.getClass());
    }

}
