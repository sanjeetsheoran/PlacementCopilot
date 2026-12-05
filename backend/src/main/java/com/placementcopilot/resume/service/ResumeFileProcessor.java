package com.placementcopilot.resume.service;

import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.storage.FileStorageProperties;
import com.placementcopilot.resume.entity.Resume;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ResumeFileProcessor {

    private static final int MAX_EXTRACTED_TEXT_CHARS = 50_000;
    private final FileStorageProperties storageProperties;

    public ResumeFileProcessor(FileStorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    public ProcessedResume process(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_FILE", "Please select a non-empty PDF or DOCX file");
        }
        long maxBytes = storageProperties.getMaxResumeBytes();
        if (file.getSize() > maxBytes) {
            throw new BadRequestException(
                    "FILE_TOO_LARGE",
                    "Resume file exceeds maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB"
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("UNREADABLE_FILE", "Could not read uploaded file stream");
        }
        if (bytes.length == 0) {
            throw new BadRequestException("EMPTY_FILE", "Uploaded file has zero bytes");
        }
        if (bytes.length > maxBytes) {
            throw new BadRequestException("FILE_TOO_LARGE", "Resume file exceeds maximum allowed 5 MB size");
        }

        String sanitizedFilename = sanitizeFilename(file.getOriginalFilename());
        String extension;
        String contentType;
        String extractedText;

        if (isPdfMagic(bytes)) {
            extension = "pdf";
            contentType = Resume.MIME_PDF;
            extractedText = extractPdfText(bytes);
        } else if (isZipMagic(bytes)) {
            extension = "docx";
            contentType = Resume.MIME_DOCX;
            extractedText = extractDocxText(bytes);
        } else {
            throw new BadRequestException(
                    "INVALID_FILE_TYPE",
                    "Only valid PDF (%PDF-) and DOCX files are supported"
            );
        }

        String normalizedText = normalizeText(extractedText);
        if (!StringUtils.hasText(normalizedText)) {
            throw new BadRequestException(
                    "EMPTY_RESUME_TEXT",
                    "No selectable text could be extracted from this resume (scanned image PDFs are not supported)"
            );
        }

        if (!sanitizedFilename.toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            sanitizedFilename = sanitizedFilename + "." + extension;
        }

        return new ProcessedResume(
                sanitizedFilename,
                extension,
                contentType,
                bytes,
                bytes.length,
                sha256Hex(bytes),
                normalizedText
        );
    }

    private boolean isPdfMagic(byte[] bytes) {
        return bytes.length >= 5
                && bytes[0] == 0x25 // %
                && bytes[1] == 0x50 // P
                && bytes[2] == 0x44 // D
                && bytes[3] == 0x46 // F
                && bytes[4] == 0x2D; // -
    }

    private boolean isZipMagic(byte[] bytes) {
        return bytes.length >= 4
                && bytes[0] == 0x50 // P
                && bytes[1] == 0x4B // K
                && bytes[2] == 0x03
                && bytes[3] == 0x04;
    }

    private String extractPdfText(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw new BadRequestException("ENCRYPTED_FILE", "Password-protected PDF files are not supported");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("INVALID_FILE_TYPE", "File header matched PDF but structure is corrupted or invalid");
        }
    }

    private String extractDocxText(byte[] bytes) {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             XWPFDocument doc = new XWPFDocument(bais);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        } catch (Exception ex) {
            throw new BadRequestException("INVALID_FILE_TYPE", "File is not a valid DOCX document");
        }
    }

    private String normalizeText(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim();
        if (cleaned.length() > MAX_EXTRACTED_TEXT_CHARS) {
            return cleaned.substring(0, MAX_EXTRACTED_TEXT_CHARS);
        }
        return cleaned;
    }

    private String sanitizeFilename(String rawFilename) {
        if (!StringUtils.hasText(rawFilename)) {
            return "resume";
        }
        String leaf = Path.of(rawFilename.replace('\\', '/')).getFileName().toString();
        String cleaned = leaf.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!StringUtils.hasText(cleaned)) {
            return "resume";
        }
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public record ProcessedResume(
            String sanitizedFilename,
            String extension,
            String contentType,
            byte[] bytes,
            long fileSizeBytes,
            String sha256Hash,
            String extractedText
    ) {
    }
}
