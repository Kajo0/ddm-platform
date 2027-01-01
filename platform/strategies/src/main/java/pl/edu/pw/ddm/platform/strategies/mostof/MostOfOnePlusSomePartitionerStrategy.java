package pl.edu.pw.ddm.platform.strategies.mostof;

import com.google.common.collect.Iterables;
import lombok.extern.slf4j.Slf4j;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionFileCreator;
import pl.edu.pw.ddm.platform.interfaces.data.strategy.PartitionerStrategy;
import pl.edu.pw.ddm.platform.strategies.PartitionerStrategies;
import pl.edu.pw.ddm.platform.strategies.utils.Utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Random;

import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.LABEL_COUNT;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atLeast;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atMost;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.below;

@Slf4j
public class MostOfOnePlusSomePartitionerStrategy implements PartitionerStrategy {

    @Override
    public String name() {
        return PartitionerStrategies.MOST_OF_ONE_PLUS_SOME;
    }

    @Override
    public String description() {
        return "Every node gets most of one label and a small part of others.";
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("additionalClassesNumber", Integer.class,
                        "How many other labels to add to a node",
                        "2 - two more labels",
                        "0 - none",
                        "-1 - all but one of the missing labels")
                        .within(atLeast("0 - " + LABEL_COUNT), atMost(LABEL_COUNT))
                        .defaultsTo("0")
                        .startWith("2"),
                CustomParamDesc.of("emptyWorkerFill", Integer.class,
                        "How many labels a node gets when there are more nodes than labels",
                        "1 - one label",
                        "0 - all labels")
                        .within(atLeast("0"), atMost(LABEL_COUNT))
                        .defaultsTo("0")
                        .startWith("1"),
                CustomParamDesc.of("fillEmptyButPercent", Double.class,
                        "Share of a label that stays on its own node, the rest goes to nodes that would be "
                                + "empty",
                        "0.8 - 20% goes to empty nodes")
                        .within(atLeast("0"), below("1"))
                        .defaultsTo("0.8")
                        .startWith("0.8"),
                CustomParamDesc.of("additionalClassesPercent", Double.class,
                        "Share of data used for the added labels",
                        "0.05 - 5%")
                        .within(atLeast("0"), below("1 - ${fillEmptyButPercent}"))
                        .defaultsTo("0.05")
                        .startWith("0.05")
        );
    }

    @Override
    public List<Path> partition(DataDesc dataDesc, StrategyParameters strategyParameters,
                                PartitionFileCreator partitionFileCreator) throws IOException {
        var labels = Utils.countLabels(dataDesc);
        var params = Utils.simpleNumericParams(strategyParameters.getCustomParams());

        var labelsPreparer = new ScatteringLabelsPreparer(strategyParameters.getPartitions(), labels.keySet()
                .size(), params.getOrDefault("additionalClassesNumber", 0d)
                .intValue(), params.getOrDefault("emptyWorkerFill", 0d)
                .intValue());
        var labelScattering = labelsPreparer.prepare();
        log.info("Prepared labels scattering: '{}'.", labelScattering);

        var amountsPreparer =
                new ScatteringAmountsPreparer(labels, labelScattering, params.getOrDefault("fillEmptyButPercent", 0.8),
                        params.getOrDefault("additionalClassesPercent", 0.05));
        var amountScattering = amountsPreparer.prepare();
        log.info("Prepared amounts scattering: '{}'.", amountScattering);

        int workers = strategyParameters.getPartitions();
        Random rand;
        if (strategyParameters.getSeed() != null) {
            rand = new Random(strategyParameters.getSeed());
        } else {
            rand = new Random();
        }

        List<Path> tempFiles = partitionFileCreator.create(workers);
        Path path = Path.of(Iterables.getOnlyElement(dataDesc.getFilesLocations()));
        Files.readAllLines(path)
                .forEach(l -> {
                    try {
                        String label = l.split(dataDesc.getSeparator())[dataDesc.getLabelIndex()];
                        int fileNumber;

                        boolean again;
                        do {
                            fileNumber = rand.nextInt(workers);
                            again = amountScattering.get(fileNumber, label) <= 0;
                            if (!again) {
                                amountScattering.decrease(fileNumber, label);
                            }
                        } while (again);

                        Path tempFile = tempFiles.get(fileNumber);
                        Files.writeString(tempFile, l + System.lineSeparator(), StandardOpenOption.APPEND);
                    } catch (IOException e) {
                        // TODO optimize
                        e.printStackTrace();
                    }
                });
        log.info("Amount scattering is empty now? = '{}' of scattering -> '{}'.", amountScattering.isEmpty(),
                amountScattering);

        return tempFiles;
    }

}
