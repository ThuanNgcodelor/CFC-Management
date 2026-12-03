package com.cfc.system.office.service;

import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeDocumentBook;
import com.cfc.system.office.entity.OfficeStorage;
import com.cfc.system.office.repository.OfficeDocumentBookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Renders {@code documentNumber} from a DOCUMENT_TYPE's optional numbering template. Opt-in per type
 * and OFF by default: a type with a null/blank {@link OfficeCatalog#getNumberingTemplate()} never
 * calls this class, so every existing and new type keeps the plain hand-typed documentNumber unless
 * an admin deliberately configures and enables a template for that specific type.
 */
@Component
@RequiredArgsConstructor
class OfficeNumberingService {

    private final OfficeDocumentBookRepository books;

    /**
     * Every template usage requires a book, since the running counter lives on the book row, not on
     * the type or storage directly (see DECISIONS.md 2026-12-03). {@code {counter}} and
     * {@code {bookcounter}} resolve identically for the same reason: a document type without a book
     * has no sequence to render.
     */
    @Transactional
    String generate(OfficeCatalog type, OfficeStorage storage, String bookId, LocalDate issueDate) {
        if (bookId == null || bookId.isBlank()) {
            throw OfficeException.badRequest("Loại văn bản này dùng số tự sinh: hãy chọn sổ văn bản.");
        }
        OfficeDocumentBook book = books.findById(bookId).filter(OfficeDocumentBook::isActive)
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy sổ văn bản hoặc sổ đã ngưng dùng."));
        if (!book.getStorageId().equals(storage.getId())) {
            throw OfficeException.badRequest("Sổ văn bản không thuộc kho văn bản đã chọn.");
        }
        if (book.getTypeId() != null && !book.getTypeId().equals(type.getId())) {
            throw OfficeException.badRequest("Sổ văn bản không dùng cho loại văn bản này.");
        }
        books.increment(book.getId());
        long counter = books.findById(book.getId())
                .orElseThrow(() -> new IllegalStateException("Sổ văn bản biến mất ngay sau khi tăng số."))
                .getCounter();
        return render(type.getNumberingTemplate(), counter, issueDate, storage.getIssuingUnitCode());
    }

    static String render(String template, long counter, LocalDate issueDate, String publisherCode) {
        LocalDate effective = issueDate != null ? issueDate : LocalDate.now();
        return template
                .replace("{counter}", String.valueOf(counter))
                .replace("{bookcounter}", String.valueOf(counter))
                .replace("{day}", pad2(effective.getDayOfMonth()))
                .replace("{month}", pad2(effective.getMonthValue()))
                .replace("{year}", String.valueOf(effective.getYear()))
                .replace("{publisher}", publisherCode == null ? "" : publisherCode);
    }

    private static String pad2(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
