package com.cfc.system.platform.files;

import java.nio.file.Path;
import java.util.regex.Pattern;

/** Content-addressed path layout shared by {@link LocalFileStorage} and the root-migration job. */
final class FileStorageLayout {

    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

    private FileStorageLayout() {
    }

    static Path path(Path root, String hash) {
        if (hash == null || !SHA256.matcher(hash).matches()) {
            throw new IllegalArgumentException("Invalid content hash");
        }
        return root.resolve(hash.substring(0, 2)).resolve(hash.substring(2, 4)).resolve(hash);
    }
}
