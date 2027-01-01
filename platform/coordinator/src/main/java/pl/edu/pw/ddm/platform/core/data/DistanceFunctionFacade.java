package pl.edu.pw.ddm.platform.core.data;

import java.util.Optional;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NonNull;
import lombok.SneakyThrows;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import pl.edu.pw.ddm.platform.core.data.dto.DistanceFunctionDescDto;
import pl.edu.pw.ddm.platform.core.data.dto.StoredJarDto;
import pl.edu.pw.ddm.platform.core.instance.InstanceFacade;
import pl.edu.pw.ddm.platform.core.instance.dto.InstanceAddrDto;
import pl.edu.pw.ddm.platform.core.util.Json;
import tools.jackson.core.JacksonException;

@Slf4j
@Service
@AllArgsConstructor
public class DistanceFunctionFacade {

    private final InstanceFacade instanceFacade;
    private final DistanceFunctionLoader distanceFunctionLoader;
    private final DistanceFunctionBroadcaster broadcaster;

    @SneakyThrows
    public String load(@NonNull DistanceFunctionFacade.LoadRequest request) {
        return distanceFunctionLoader.save(request.file.getOriginalFilename(), request.file.getBytes());
    }

    public String broadcast(@NonNull BroadcastRequest request) {
        var req = InstanceFacade.AddressRequest.of(request.instanceId);
        var addr = instanceFacade.addresses(req)
                .stream()
                .filter(InstanceAddrDto::isMaster)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No master node for instance."));

        var distFunc = distanceFunctionLoader.getDistanceFunctionDesc(request.distanceFunctionId);
        if (distFunc == null) {
            throw new IllegalArgumentException("No distance function with id: " + request.distanceFunctionId);
        }

        var result = broadcaster.broadcast(addr, distFunc);
        instanceFacade.updateDistanceFunctionScatter(request.instanceId, request.distanceFunctionId);
        return result;
    }

    public DistanceFunctionDescDto description(@NonNull DescriptionRequest request) {
        // TODO more checks
        return Optional.of(request)
                .map(DescriptionRequest::getDistanceFunctionId)
                .map(distanceFunctionLoader::getDistanceFunctionDesc)
                .map(DataDescMapper.INSTANCE::map)
                .get();
    }

    public Optional<StoredJarDto> find(@NonNull String nameOrId) {
        return distanceFunctionLoader.allDistanceFunctionInfo()
                .values()
                .stream()
                .filter(desc -> nameOrId.equals(desc.getId()) || nameOrId.equals(desc.getFunctionName()))
                .findFirst()
                .map(desc -> new StoredJarDto(desc.getId(), desc.getOriginalName(), distanceFunctionLoader.load(desc.getId())));
    }

    public String restore(@NonNull String name, @NonNull byte[] jar) {
        return distanceFunctionLoader.save(name, jar);
    }

    // TODO remove debug
    public String info() {
        try {
            return Json.FILE.writeValueAsString(distanceFunctionLoader.allDistanceFunctionInfo());
        } catch (JacksonException e) {
            return distanceFunctionLoader.allDistanceFunctionInfo()
                    .toString();
        }
    }

    @Value(staticConstructor = "of")
    public static class LoadRequest {

        @NonNull
        private final MultipartFile file;
    }

    @Builder
    public static class BroadcastRequest {

        @NonNull
        private final String instanceId;

        @NonNull
        private final String distanceFunctionId;
    }

    @Value(staticConstructor = "of")
    public static class DescriptionRequest {

        @NonNull
        private final String distanceFunctionId;
    }

}
