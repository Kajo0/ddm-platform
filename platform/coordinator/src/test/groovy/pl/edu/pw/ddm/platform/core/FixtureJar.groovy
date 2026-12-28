package pl.edu.pw.ddm.platform.core

import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class FixtureJar {

    static File of(Class<?>... classes) {
        def jar = File.createTempFile('fixture', '.jar')
        jar.deleteOnExit()
        new JarOutputStream(jar.newOutputStream()).withCloseable { out ->
            classes.each { type ->
                def path = type.name.replace('.', '/') + '.class'
                out.putNextEntry(new JarEntry(path))
                out.write(type.classLoader.getResourceAsStream(path).bytes)
                out.closeEntry()
            }
        }
        jar
    }

}
