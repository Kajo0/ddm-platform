package pl.edu.pw.ddm.platform.core.instance.dto;

import java.util.List;

import lombok.Data;

@Data
public class InstanceSetupDto {

    private String type;
    private List<Node> nodes = List.of();
    private Host host;

    @Data
    public static class Node {

        private String type;
        private Integer cpu;
        private Integer memoryInGb;
        private Integer diskInGb;
        private String image;
        private String java;
    }

    @Data
    public static class Host {

        private Integer cores;
        private Long memoryInBytes;
        private String processor;
        private String system;
        private String docker;
    }

}
