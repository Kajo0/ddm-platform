package pl.edu.pw.ddm.platform.core.instance;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.zerodep.ZerodepDockerHttpClient;

final class DockerClients {

    private DockerClients() {
    }

    static DockerClient create() {
        var config = DefaultDockerClientConfig.createDefaultConfigBuilder()
                .build();
        var http = new ZerodepDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .build();
        return DockerClientImpl.getInstance(config, http);
    }

}
