package com.booking.system.platform.files;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/** Content-addressed byte store. Call it outside any database transaction. */
public interface FileStorage {

    record StoredContent(String sha256, long sizeBytes) {
    }

    StoredContent store(InputStream input) throws IOException;

    Path locate(String sha256) throws IOException;
}
