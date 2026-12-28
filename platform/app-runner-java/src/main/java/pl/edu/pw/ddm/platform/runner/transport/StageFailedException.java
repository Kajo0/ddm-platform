package pl.edu.pw.ddm.platform.runner.transport;

public class StageFailedException extends RuntimeException {

    private final int nodeIndex;

    public StageFailedException(int nodeIndex, String address, String message) {
        super("node " + nodeIndex + " (" + address + "): " + message);
        this.nodeIndex = nodeIndex;
    }

    public int nodeIndex() {
        return nodeIndex;
    }

}
