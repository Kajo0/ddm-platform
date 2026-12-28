package pl.edu.pw.ddm.platform.runner.fixture;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public class BigInput implements Serializable {

    private static final int CHUNK = 1_000_000;

    private final int chunks;
    private transient byte[] payload;

    public BigInput(int megabytes) {
        this.chunks = megabytes;
    }

    private void writeObject(ObjectOutputStream stream) throws IOException {
        stream.defaultWriteObject();
        var chunk = new byte[CHUNK];
        for (int i = 0; i < chunks; ++i) {
            stream.write(chunk);
        }
    }

    private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
        stream.defaultReadObject();
        payload = new byte[chunks * CHUNK];
        stream.readFully(payload);
    }

}
