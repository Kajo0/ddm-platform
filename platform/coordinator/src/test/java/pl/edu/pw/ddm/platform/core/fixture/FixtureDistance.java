package pl.edu.pw.ddm.platform.core.fixture;

import pl.edu.pw.ddm.platform.interfaces.data.Data;
import pl.edu.pw.ddm.platform.interfaces.data.DistanceFunction;

public class FixtureDistance implements DistanceFunction {

    @Override
    public String name() {
        return "fixture-distance";
    }

    @Override
    public double distance(Data first, Data second) {
        return 0;
    }

    @Override
    public double distance(double[] first, double[] second) {
        return 0;
    }

    @Override
    public double distance(String[] first, String[] second) {
        return 0;
    }

}
