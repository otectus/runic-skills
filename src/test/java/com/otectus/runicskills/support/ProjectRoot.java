package com.otectus.runicskills.support;

import java.io.File;
import java.nio.file.Path;

/**
 * The repository root, for the source-scanning tests.
 *
 * <p>ModDevGradle runs the unit tests inside a bootstrapped game whose game directory, and so whose
 * working directory, is {@code build/minecraft-junit}. A path relative to {@code user.dir} therefore
 * names a file under the build directory, not the repository. {@code build.gradle} passes the real
 * root as {@code runicskills.projectRoot}; outside Gradle (an IDE runner started in the repository)
 * the working directory is the fallback.
 */
public final class ProjectRoot {
    public static final String PROPERTY = "runicskills.projectRoot";

    private ProjectRoot() {}

    public static String dir() {
        String configured = System.getProperty(PROPERTY);
        return configured == null || configured.isBlank() ? System.getProperty("user.dir") : configured;
    }

    public static Path path(String relative) {
        return Path.of(dir()).resolve(relative);
    }

    public static File file(String relative) {
        return new File(dir(), relative);
    }
}
