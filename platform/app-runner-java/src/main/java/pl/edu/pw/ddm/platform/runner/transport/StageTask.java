package pl.edu.pw.ddm.platform.runner.transport;

import java.io.Serializable;

import pl.edu.pw.ddm.platform.runner.InitParamsDto;

public record StageTask(StageKind kind, String processorClassName, int stageIndex, int nodeIndex,
                        InitParamsDto init, Serializable input) implements Serializable {
}
