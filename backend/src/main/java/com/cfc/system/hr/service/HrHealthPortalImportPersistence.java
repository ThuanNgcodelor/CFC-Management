package com.cfc.system.hr.service;

import com.cfc.system.hr.entity.HrAuditable;
import com.cfc.system.hr.entity.HrHealthPortalImportBatch;
import com.cfc.system.hr.entity.HrHealthPortalImportRow;
import com.cfc.system.hr.importer.HrImportActor;
import com.cfc.system.hr.repository.HrHealthPortalImportBatchRepository;
import com.cfc.system.hr.repository.HrHealthPortalImportRowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HrHealthPortalImportPersistence {

    private final HrHealthPortalImportBatchRepository batchRepository;
    private final HrHealthPortalImportRowRepository rowRepository;

    @Transactional
    public HrHealthPortalImportBatch saveConfirmed(
            HrHealthPortalImportBatch batch,
            List<HrHealthPortalImportRow> rows,
            HrImportActor actor
    ) {
        initializeAudit(batch, actor);
        batchRepository.save(batch);
        for (HrHealthPortalImportRow row : rows) {
            row.setBatch(batch);
            initializeAudit(row, actor);
        }
        rowRepository.saveAll(rows);
        return batch;
    }

    private static void initializeAudit(HrAuditable value, HrImportActor actor) {
        value.setCreatedByActor(actor.subject());
        value.setUpdatedByActor(actor.subject());
    }
}
