package com.cfc.system.platform.files;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlatformFileRepository extends JpaRepository<PlatformFile, String> {

    @Query("select coalesce(sum(f.sizeBytes), 0) from PlatformFile f")
    long sumSizeBytes();
}
