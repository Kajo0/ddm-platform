package pl.edu.pw.ddm.platform.runner.fixture;

import pl.edu.pw.ddm.platform.interfaces.model.LocalModel;

public class BigModel implements LocalModel {

    private final byte[] payload;

    public BigModel(int size) {
        this.payload = new byte[size];
    }

}
