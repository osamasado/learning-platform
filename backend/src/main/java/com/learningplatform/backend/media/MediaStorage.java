package com.learningplatform.backend.media;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.core.io.Resource;

/**
 * Where uploaded bytes live. Metadata stays in PostgreSQL ({@link MediaAsset}); implementations only
 * deal in opaque, randomly generated keys.
 *
 * <p>TODO(production): the only implementation is {@link LocalFileSystemMediaStorage}, which is for
 * development and single-node setups. A production deployment needs an object-storage implementation
 * (S3-compatible or similar) configured with externally managed credentials; nothing is invented here.
 */
public interface MediaStorage {

    void put(String key, InputStream content) throws IOException;

    /** Returns a resource for the stored bytes (supports HTTP range requests); throws if the key is unknown. */
    Resource load(String key);

    void delete(String key) throws IOException;
}
