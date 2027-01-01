package pl.edu.pw.ddm.platform.algorithms.classification.dmeb;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.LabeledObservation;
import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.MEBClustering;
import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.MEBModel;
import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.SVMModel;
import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.Utils;
import pl.edu.pw.ddm.platform.algorithms.classification.dmeb.utils.WekaSVMClassification;
import pl.edu.pw.ddm.platform.distfunc.EuclideanDistance;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalProcessor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.GlobalUpdater;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalProcessor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.LocalRepeater;
import pl.edu.pw.ddm.platform.interfaces.data.Data;
import pl.edu.pw.ddm.platform.interfaces.data.DataProvider;
import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction;
import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ResultCollector;
import pl.edu.pw.ddm.platform.interfaces.data.SampleProvider;
import pl.edu.pw.ddm.platform.interfaces.mining.Classifier;

import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.SAMPLE_COUNT;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atLeast;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atMost;

public class DMeb implements LocalProcessor<MEBBaseMethodLocalRepresentatives>,
        GlobalProcessor<MEBBaseMethodLocalRepresentatives, MEBBaseMethodChosenRepresentatives>,
        LocalRepeater<MEBBaseMethodLocalRepresentatives, MEBBaseMethodDeClustered, MEBBaseMethodChosenRepresentatives>,
        GlobalUpdater<MEBBaseMethodDeClustered, DMeb>,
        AlgorithmConfig,
        Classifier {

    private SVMModel globalSVM;

    @Override
    public MEBBaseMethodLocalRepresentatives processLocal(DataProvider dataProvider, ParamProvider paramProvider) {
        printParams(paramProvider);

        List<LabeledObservation> labeledObservations = toLabeledObservation(dataProvider.training());
        // FIXME unused partitionId?
        int partitionId = 0;
        int trainingSize = dataProvider.training().size();
        int mebClusters = paramProvider.provideNumeric("meb_clusters", 32d).intValue();
        int labelMultiplier = 1;
        if (mebClusters == -2) {
            labelMultiplier = (int) dataProvider.training()
                    .stream()
                    .map(Data::getLabel)
                    .distinct()
                    .count();
            System.out.println("  [[FUTURE LOG]] Found " + labelMultiplier + " in " + trainingSize + " data samples");
        }
        if (mebClusters <= 0) {
            mebClusters = (int) Math.max(2, Math.ceil(Math.pow(Math.log(trainingSize), 2)));
            mebClusters *= labelMultiplier;
            mebClusters = (int) Math.min(mebClusters, Math.ceil((float) trainingSize / 2));
            System.out.println("  [[FUTURE LOG]] MEB clusters calculated=" + mebClusters);
        }

        boolean debug = Boolean.TRUE.toString().equals(paramProvider.provide("debug", "false"));
        String initMethod = paramProvider.provide("init_kmeans_method", "k-means++");
        DistanceFunction distanceFunction = Optional.ofNullable(paramProvider.distanceFunction())
                .orElseGet(EuclideanDistance::new);
        MEBModel mebModel = new MEBClustering(mebClusters, initMethod, distanceFunction, debug)
                .perform(labeledObservations, partitionId);

        Set<LabeledObservation> representativeList = mebModel.getClusterList().stream()
                .flatMap(cluster -> {
                    if (Utils.moreThanOneClass(cluster.getClusterElementList())) {
                        return cluster.getClusterElementList().stream();
                    } else {
                        return Stream.of(cluster.squashToCentroid());
                    }
                })
                .collect(Collectors.toSet());

        System.out.println("  [[FUTURE LOG]] processLocal: representativeList=" + representativeList.size()
                + ", labeledObservations=" + labeledObservations.size());
        return new MEBBaseMethodLocalRepresentatives(mebModel, trainingSize);
    }

    private List<LabeledObservation> toLabeledObservation(Collection<Data> training) {
        return training.stream()
                .map(d -> new LabeledObservation(Integer.parseInt(d.getId()), d.getNumericAttributes(), (int) Double.parseDouble(d.getLabel()))) // FIXME int label/index
                .collect(Collectors.toList());
    }

    @Override
    public MEBBaseMethodChosenRepresentatives processGlobal(Collection<MEBBaseMethodLocalRepresentatives> localModels, ParamProvider paramProvider) {
        List<LabeledObservation> trainingSet = localModels.stream()
                .flatMap(localModel -> localModel.getRepresentativeList().stream())
                .collect(Collectors.toList());
        System.out.println("  [[FUTURE LOG]] processGlobal: trainingSet=" + trainingSet.size());

        String kernel = paramProvider.provide("kernel");
        SVMModel svmModel = new WekaSVMClassification(kernel, seed(paramProvider)).train(trainingSet);

        List<LabeledObservation> observations = localModels.stream().flatMap(m ->
                m.getMebModel().getClusterList().stream()
                        // FIXME KJ
                        // no SVs = linear model..
                        .filter(cluster -> svmModel.getSVs().isEmpty() || cluster.containsAny(svmModel.getSVs()))
                        .flatMap(cluster -> cluster.getClusterElementList().stream()))
                .collect(Collectors.toList());

        System.out.println("  [[FUTURE LOG]] processGlobal: observations=" + observations.size()
                + ", svs=" + svmModel.getSVs().size());
        return new MEBBaseMethodChosenRepresentatives(observations);
    }

    @Override
    public MEBBaseMethodDeClustered repeatLocal(MEBBaseMethodChosenRepresentatives gModel, MEBBaseMethodLocalRepresentatives lModel, DataProvider dataProvider, ParamProvider paramProvider) {
        System.out.println("  [[FUTURE LOG]] repeatLocal: before observations=" + lModel.getMebModel().getClusterList().size());
        List<LabeledObservation> observations = lModel.getMebModel()
                .getClusterList()
                .stream()
                .filter(cluster -> cluster.containsAny(gModel.getRepresentativeList()))
                .flatMap(cluster -> cluster.getClusterElementList().stream())
                .collect(Collectors.toList());

        System.out.println("  [[FUTURE LOG]] repeatLocal: after observations=" + observations.size());
        return new MEBBaseMethodDeClustered(observations);
    }

    @Override
    public DMeb updateGlobal(Collection<MEBBaseMethodDeClustered> localModels, ParamProvider paramProvider) {
        List<LabeledObservation> trainingSet = localModels.stream()
                .flatMap(localModel -> localModel.getRepresentativeList().stream())
                .collect(Collectors.toList());
        System.out.println("  [[FUTURE LOG]] updateGlobal: trainingSet=" + trainingSet.size());

        String kernel = paramProvider.provide("kernel");
        globalSVM = new WekaSVMClassification(kernel, seed(paramProvider)).train(trainingSet);

        System.out.println("  [[FUTURE LOG]] updateGlobal: svs=" + globalSVM.getSVs().size());
        return this;
    }

    @Override
    public void classify(SampleProvider sampleProvider, ParamProvider paramProvider, ResultCollector resultCollector) {
        sampleProvider.forEachRemaining(sample -> resultCollector.collect(sample.getId(), String.valueOf(globalSVM.classify(sample.getNumericAttributes()))));
    }

    @Override
    public String name() {
        return "D-MEB";
    }

    @Override
    public String description() {
        return "Every node clusters its data into balls (MEB) and sends representatives. The global step finds "
                + "support vectors and asks only for the samples around them to train one SVM. Labels must be "
                + "numbers.";
    }

    @Override
    public boolean onlyNumericLabels() {
        return true;
    }

    @Override
    public boolean onlyNumerical() {
        return true;
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("kernel", String.class, null,
                        "Kernel of the SVM. Required",
                        "rbf - curved borders between labels",
                        "linear - straight borders")
                        .onlyListed()
                        .startWith("rbf"),
                CustomParamDesc.of("meb_clusters", Integer.class, "32",
                        "Number of clusters on every node",
                        "-1 - calculated from the number of samples",
                        "-2 - as -1, multiplied by the number of labels")
                        .within(atLeast("1"), atMost(SAMPLE_COUNT))
                        .alsoAllowing("-1", "-2")
                        .startWith("-1"),
                CustomParamDesc.of("init_kmeans_method", String.class, "k-means++",
                        "How K-means chooses its first centroids",
                        "k-means++ - spread over the data",
                        "Random - random samples",
                        "Canopy",
                        "Farthest first")
                        .onlyListed()
                        .startWith("k-means++"),
                CustomParamDesc.of("seed", Integer.class, null,
                        "The same seed repeats a run. Without it every run is different")
                        .startWith(CustomParamDesc.RANDOM_SEED),
                CustomParamDesc.of("debug", Boolean.class, "false", "Write more to the log")
        );
    }

    @Override
    public DdmPipeline pipeline() {
        return CentralDdmPipeline.builder()
                .local(DMeb.class)
                .global(DMeb.class)
                .repeatLocal(DMeb.class)
                .lastGlobal(DMeb.class);
    }

    static Long seed(ParamProvider paramProvider) {
        Double seed = paramProvider.provideNumeric("seed");
        if (seed != null) {
            return seed.longValue();
        } else {
            return null;
        }
    }

    private void printParams(ParamProvider paramProvider) {
        System.out.println("---------------------------------");
        System.out.println("-     PARAMS                    -");
        System.out.println("---------------------------------");
        paramProvider.allParams()
                .forEach((k, v) -> System.out.println("  " + k + "=" + v));
        System.out.println("---------------------------------");
    }

}
