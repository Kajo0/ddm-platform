package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.data.ParamProvider;
import pl.edu.pw.ddm.platform.interfaces.data.ResultCollector;
import pl.edu.pw.ddm.platform.interfaces.data.SampleProvider;
import pl.edu.pw.ddm.platform.interfaces.mining.Clustering;

public class TotalClustering implements Clustering {

    private final int total;

    public TotalClustering(int total) {
        this.total = total;
    }

    @Override
    public void cluster(SampleProvider sampleProvider, ParamProvider paramProvider, ResultCollector resultCollector) {
        sampleProvider.forEachRemaining(sample -> resultCollector.collect(sample.getId(), total));
    }

    @Override
    public String name() {
        return "total";
    }

}
