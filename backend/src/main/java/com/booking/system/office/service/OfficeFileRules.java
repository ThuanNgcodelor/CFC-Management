package com.booking.system.office.service;

import com.booking.system.office.api.OfficeException;

import java.io.IOException;
import java.io.InputStream;
import java.util.HexFormat;
import java.util.Map;

/** Accepts a closed list of office formats and checks that the bytes match the extension. */
final class OfficeFileRules {

    static final long MAX_BYTES = 25L * 1024 * 1024;
    static final int MAX_FILES = 20;
    private static final int HEADER_BYTES = 12;
    private static final int NAME_LIMIT = 255;

    private static final String ZIP = "504b0304";
    private static final String OLE = "d0cf11e0";

    private record Format(String contentType, String signature) {
    }

    private static final Map<String, Format> FORMATS = Map.ofEntries(
            Map.entry("pdf", new Format("application/pdf", "25504446")),
            Map.entry("png", new Format("image/png", "89504e47")),
            Map.entry("jpg", new Format("image/jpeg", "ffd8ff")),
            Map.entry("jpeg", new Format("image/jpeg", "ffd8ff")),
            Map.entry("doc", new Format("application/msword", OLE)),
            Map.entry("xls", new Format("application/vnd.ms-excel", OLE)),
            Map.entry("ppt", new Format("application/vnd.ms-powerpoint", OLE)),
            Map.entry("docx", new Format("application/vnd.openxmlformats-officedocument.wordprocessingml.document", ZIP)),
            Map.entry("xlsx", new Format("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ZIP)),
            Map.entry("pptx", new Format("application/vnd.openxmlformats-officedocument.presentationml.presentation", ZIP)));

    private OfficeFileRules() {
    }

    static String safeName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"<>:|?*]", "_").trim();
        if (name.length() > NAME_LIMIT) {
            name = name.substring(name.length() - NAME_LIMIT);
        }
        return name;
    }

    /** Returns the content type derived from the extension, never the one sent by the client. */
    static String requireSupported(String name, long size, InputStream input) throws IOException {
        if (size <= 0 || size > MAX_BYTES) {
            throw OfficeException.badRequest("Tệp \"" + name + "\" rỗng hoặc vượt quá 25 MB.");
        }
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase();
        Format format = FORMATS.get(extension);
        byte[] header = input.readNBytes(HEADER_BYTES);
        if (format == null || !HexFormat.of().formatHex(header).startsWith(format.signature())) {
            throw OfficeException.badRequest("Tệp \"" + name + "\" không đúng định dạng cho phép (PDF, Word, Excel, PowerPoint, PNG, JPG).");
        }
        return format.contentType();
    }
}
