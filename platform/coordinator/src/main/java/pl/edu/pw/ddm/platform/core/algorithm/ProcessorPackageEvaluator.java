package pl.edu.pw.ddm.platform.core.algorithm;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;

import lombok.Value;
import pl.edu.pw.ddm.platform.core.util.JarReflections;
import pl.edu.pw.ddm.platform.interfaces.algorithm.AlgorithmConfig;
import pl.edu.pw.ddm.platform.interfaces.algorithm.DdmPipeline;
import pl.edu.pw.ddm.platform.interfaces.mining.MiningMethod;

class ProcessorPackageEvaluator {

    TypePackageDto callForPackageName(File jar) throws IOException, NoSuchMethodException, IllegalAccessException, InvocationTargetException, InstantiationException {
        var url = new URL[]{jar.toURI().toURL()};
        try (URLClassLoader loader = new URLClassLoader(url)) {
            var clazz = JarReflections.implementations(loader, MiningMethod.class)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Mining method not found in jar: " + jar.getName()))
                    .getConstructor()
                    .newInstance();

            return TypePackageDto.of(clazz.getClass().getPackageName(), clazz.type(), clazz.name());
        }
    }

    DdmPipeline callForAlgorithmConfig(File jar) throws IOException, NoSuchMethodException, IllegalAccessException, InvocationTargetException, InstantiationException {
        var url = new URL[]{jar.toURI().toURL()};
        try (URLClassLoader loader = new URLClassLoader(url)) {
            var clazz = JarReflections.implementations(loader, AlgorithmConfig.class)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Algorithm config not found in jar: " + jar.getName()))
                    .getConstructor()
                    .newInstance();

            return clazz.pipeline();
        }
    }

    @Value(staticConstructor = "of")
    static class TypePackageDto {

        private String packageName;
        private String algorithmType;
        private String algorithmName;
    }

}
