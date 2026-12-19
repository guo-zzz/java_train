package edu.csu.campusloop.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class StorageDirectoryCheck implements InitializingBean {

    private final Environment environment;

    public StorageDirectoryCheck(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        for (String directory : List.of("upload", "certificate", "backup")) {
            String key = "campus-loop.storage." + directory;
            Path path = Path.of(environment.getRequiredProperty(key));
            if (!path.isAbsolute() || !Files.isDirectory(path)) {
                throw new IllegalStateException(key + " must point to an existing absolute directory");
            }
            try {
                Files.delete(Files.createTempFile(path, ".campus-loop-", ".probe"));
            } catch (IOException e) {
                throw new IllegalStateException(key + " must be writable by the application", e);
            }
        }
    }
}
