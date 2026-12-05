package com.placementcopilot.phase5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.storage.FileStorageProperties;
import com.placementcopilot.common.storage.LocalFileStorageService;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.service.ResumeFileProcessor;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ResumeFileValidationAndStorageUnitTest {

    @TempDir
    Path tempDir;

    static byte[] createPdfBytes(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            if (text != null && !text.isBlank()) {
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText(text);
                    cs.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    static byte[] createDocxBytes(String text) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph p = doc.createParagraph();
            p.createRun().setText(text);
            doc.write(out);
            return out.toByteArray();
        }
    }

    private ResumeFileProcessor newProcessor() {
        FileStorageProperties props = new FileStorageProperties();
        props.setMaxResumeBytes(5L * 1024L * 1024L);
        return new ResumeFileProcessor(props);
    }

    @Test
    void processesValidPdfAndDocxStreamsWithMagicByteValidation() throws Exception {
        ResumeFileProcessor processor = newProcessor();

        byte[] pdfBytes = createPdfBytes("Software Engineer Java Spring Boot SQL");
        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "../evil/my_resume.pdf", "application/octet-stream", pdfBytes
        );
        ResumeFileProcessor.ProcessedResume pdf = processor.process(pdfFile);
        assertThat(pdf.extension()).isEqualTo("pdf");
        assertThat(pdf.contentType()).isEqualTo(Resume.MIME_PDF);
        assertThat(pdf.sanitizedFilename()).isEqualTo("my_resume.pdf");
        assertThat(pdf.extractedText()).contains("Software Engineer Java Spring Boot SQL");

        byte[] docxBytes = createDocxBytes("Backend Developer Docker Kubernetes");
        MockMultipartFile docxFile = new MockMultipartFile(
                "file", "cv.docx", Resume.MIME_DOCX, docxBytes
        );
        ResumeFileProcessor.ProcessedResume docx = processor.process(docxFile);
        assertThat(docx.extension()).isEqualTo("docx");
        assertThat(docx.contentType()).isEqualTo(Resume.MIME_DOCX);
        assertThat(docx.extractedText()).contains("Backend Developer Docker Kubernetes");
    }

    @Test
    void rejectsSpoofedNonPdfNonDocxEmptyOversizedAndBlankTextResumes() throws Exception {
        ResumeFileProcessor processor = newProcessor();

        // Spoofed plain text / MZ exe disguised as .pdf
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "fake.pdf", Resume.MIME_PDF, "MZ_NOT_A_PDF".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> processor.process(fakePdf))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("INVALID_FILE_TYPE"));

        // Plain ZIP archive renamed to .docx (has PK header, NOT a valid DOCX structure)
        ByteArrayOutputStream zipOut = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipOut)) {
            zos.putNextEntry(new ZipEntry("hello.txt"));
            zos.write("not a docx".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        MockMultipartFile fakeDocx = new MockMultipartFile(
                "file", "archive.docx", Resume.MIME_DOCX, zipOut.toByteArray()
        );
        assertThatThrownBy(() -> processor.process(fakeDocx))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("INVALID_FILE_TYPE"));

        // Empty file
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.pdf", Resume.MIME_PDF, new byte[0]);
        assertThatThrownBy(() -> processor.process(emptyFile))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("EMPTY_FILE"));

        // Oversized (> 5 MB)
        byte[] huge = new byte[(5 * 1024 * 1024) + 128];
        MockMultipartFile oversized = new MockMultipartFile("file", "huge.pdf", Resume.MIME_PDF, huge);
        assertThatThrownBy(() -> processor.process(oversized))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("FILE_TOO_LARGE"));

        // Blank PDF (no selectable text)
        byte[] blankPdf = createPdfBytes("");
        MockMultipartFile scannedPdf = new MockMultipartFile("file", "scanned.pdf", Resume.MIME_PDF, blankPdf);
        assertThatThrownBy(() -> processor.process(scannedPdf))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("EMPTY_RESUME_TEXT"));
    }

    @Test
    void storageServiceIsolatesFilesAndBlocksPathTraversal() {
        FileStorageProperties props = new FileStorageProperties();
        props.setRoot(tempDir.toString());
        LocalFileStorageService storage = new LocalFileStorageService(props);

        UUID userId = UUID.randomUUID();
        byte[] data = "sample".getBytes(StandardCharsets.UTF_8);
        String key = storage.storeUserFile(userId, "pdf", data);

        assertThat(key).startsWith("resumes/" + userId + "/").endsWith(".pdf");
        assertThat(storage.readBytes(key)).isEqualTo(data);

        assertThatThrownBy(() -> storage.readBytes("../etc/passwd"))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("INVALID_STORAGE_PATH"));

        assertThatThrownBy(() -> storage.resolveSafePath("resumes\\..\\outside.pdf"))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> assertThat(((BadRequestException) e).getErrorCode()).isEqualTo("INVALID_STORAGE_PATH"));

        storage.deleteIfExists(key);
    }
}
