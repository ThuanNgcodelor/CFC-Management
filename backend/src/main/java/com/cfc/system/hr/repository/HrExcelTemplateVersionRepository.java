package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrExcelTemplateVersion;

import java.util.Optional;

public interface HrExcelTemplateVersionRepository extends HrRepository<HrExcelTemplateVersion, String> {
    Optional<HrExcelTemplateVersion> findByTemplateKeyAndVersionCode(String templateKey, String versionCode);

    Optional<HrExcelTemplateVersion> findByFileSha256(String fileSha256);
}
