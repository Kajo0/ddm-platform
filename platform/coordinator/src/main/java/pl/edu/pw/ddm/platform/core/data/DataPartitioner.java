package pl.edu.pw.ddm.platform.core.data;

import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto;

import java.util.List;
import java.util.Map;

interface DataPartitioner {

    List<String> partitionData(DataLoader.DataDesc dataDesc,
                               String strategy,
                               String distanceFunction,
                               String params,
                               int nodes,
                               Long seed);

    Map<String, Map<String, Long>> scatterTrain(List<InstanceAddrDto> addresses,
                                                DataLoader.DataDesc dataDesc,
                                                String strategy,
                                                String distanceFunction,
                                                String params,
                                                Long seed);

    Map<String, Map<String, Long>> scatterTestEqually(List<InstanceAddrDto> addresses,
                                                      DataLoader.DataDesc dataDesc,
                                                      String distanceFunction,
                                                      Long seed);

}
