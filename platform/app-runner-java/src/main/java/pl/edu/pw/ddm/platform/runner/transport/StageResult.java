package pl.edu.pw.ddm.platform.runner.transport;

import java.io.Serializable;

import pl.edu.pw.ddm.platform.runner.models.ModelWrapper;

public record StageResult(ModelWrapper wrapper, String error) implements Serializable {
}
