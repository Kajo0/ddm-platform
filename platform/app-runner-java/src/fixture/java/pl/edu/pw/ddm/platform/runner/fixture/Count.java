package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.model.GlobalModel;
import pl.edu.pw.ddm.platform.interfaces.model.LocalModel;

public class Count implements LocalModel, GlobalModel {

    private final int value;

    public Count(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }

}
