package pl.edu.pw.ddm.platform.core.util;

import java.lang.reflect.Modifier;
import java.net.URLClassLoader;
import java.util.stream.Stream;

import org.reflections.Reflections;
import org.reflections.util.ConfigurationBuilder;

public final class JarReflections {

    private JarReflections() {
    }

    public static <T> Stream<Class<? extends T>> implementations(URLClassLoader loader, Class<T> type) {
        return new Reflections(new ConfigurationBuilder()
                .addUrls(loader.getURLs())
                .addClassLoaders(loader))
                .getSubTypesOf(type)
                .stream()
                .filter(c -> !c.isInterface() && !Modifier.isAbstract(c.getModifiers()));
    }

}
