package pl.edu.pw.ddm.platform.algorithms.clustering.dbirch;

import lombok.NoArgsConstructor;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.algorithm.central.CentralDdmPipeline;

import java.util.List;

import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.SAMPLE_COUNT;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atLeast;
import static pl.edu.pw.ddm.platform.interfaces.ParamLimit.atMost;

@NoArgsConstructor
public class DBirchConfig implements AlgorithmConfig {

    @Override
    public DdmPipeline pipeline() {
        return CentralDdmPipeline.builder()
                .local(DBirch.class)
                .lastGlobal(DBirch.class);
    }

    @Override
    public boolean onlyNumerical() {
        return true;
    }

    @Override
    public boolean onlyNominal() {
        return false;
    }

    @Override
    public boolean onlySingleNode() {
        return false;
    }

    @Override
    public String description() {
        return "Builds a BIRCH tree on every node, then another one from the local means. Samples join the closest "
                + "global mean.";
    }

    @Override
    public List<CustomParamDesc> availableParameters() {
        return List.of(
                CustomParamDesc.of("groups", Integer.class, null,
                        "Most groups (leaves of the tree) on every node",
                        "30 - maximum 30 leaves")
                        .within(atLeast("1"), atMost(SAMPLE_COUNT))
                        .startWith(CustomParamDesc.LABEL_COUNT),
                CustomParamDesc.of("g_groups", Integer.class, null,
                        "Most groups (leaves of the tree) in the global step",
                        "3 - maximum 3 leaves")
                        .within(atLeast("1"), atMost(SAMPLE_COUNT))
                        .startWith(CustomParamDesc.LABEL_COUNT),
                CustomParamDesc.of("branching_factor", Integer.class, "50",
                        "Most sub-clusters in a tree node. One more splits the node")
                        .within(atLeast("2"))
                        .startWith("50"),
                CustomParamDesc.of("threshold", Double.class, "0.5",
                        "Radius above which a new sub-cluster starts on a node",
                        "0.1 - more sub-clusters",
                        "10.0 - fewer sub-clusters")
                        .within(atLeast("0"))
                        .startWith("0.01"),
                CustomParamDesc.of("g_threshold", Double.class, "0.5",
                        "Radius above which a new sub-cluster starts in the global step",
                        "0.1 - more sub-clusters",
                        "10.0 - fewer sub-clusters")
                        .within(atLeast("0"))
                        .startWith("0.01")
        );
    }

}
