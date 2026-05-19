package com.ecommerce.agent.service;

import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.entity.Report;
import com.ecommerce.agent.mapper.ReportMapper;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.properties.TextAlignment;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class PdfExportService {

    private static final Pattern HEADING3 = Pattern.compile("^### (.+)$");
    private static final Pattern HEADING2 = Pattern.compile("^## (.+)$");
    private static final Pattern HEADING1 = Pattern.compile("^# (.+)$");
    private static final Pattern LIST_ITEM = Pattern.compile("^- (.+)$");

    private final ReportMapper reportMapper;

    @CreditCheck(action = CreditAction.PDF_EXPORT)
    public byte[] exportReportPdf(Long reportId) {
        Report report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "报告不存在");
        }
        return renderMarkdownToPdf(report.getContent());
    }

    public byte[] renderMarkdownToPdf(String markdown) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);
            PdfFont font = PdfFontFactory.createFont("STSongStd-Light", "UniGB-UCS2-H");

            String content = markdown != null ? markdown : "";
            for (String line : content.split("\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    document.add(new Paragraph(" ").setFont(font).setFontSize(6));
                    continue;
                }
                if (trimmed.startsWith("|")) {
                    document.add(new Paragraph(trimmed).setFont(font).setFontSize(10));
                    continue;
                }
                var matcher = HEADING1.matcher(trimmed);
                if (matcher.matches()) {
                    document.add(new Paragraph(matcher.group(1)).setFont(font).setFontSize(18)
                            .setBold().setTextAlignment(TextAlignment.CENTER).setMarginBottom(12));
                    continue;
                }
                matcher = HEADING2.matcher(trimmed);
                if (matcher.matches()) {
                    document.add(new Paragraph(matcher.group(1)).setFont(font).setFontSize(14)
                            .setBold().setMarginTop(10).setMarginBottom(6));
                    continue;
                }
                matcher = HEADING3.matcher(trimmed);
                if (matcher.matches()) {
                    document.add(new Paragraph(matcher.group(1)).setFont(font).setFontSize(12)
                            .setBold().setMarginTop(8).setMarginBottom(4));
                    continue;
                }
                matcher = LIST_ITEM.matcher(trimmed);
                if (matcher.matches()) {
                    document.add(new Paragraph("• " + stripBold(matcher.group(1))).setFont(font)
                            .setFontSize(11).setMarginLeft(12));
                    continue;
                }
                document.add(new Paragraph(stripBold(trimmed)).setFont(font).setFontSize(11)
                        .setMarginBottom(4));
            }
            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "PDF 生成失败: " + e.getMessage());
        }
    }

    public String suggestFilename(LocalDate date) {
        LocalDate d = date != null ? date : LocalDate.now();
        return "运营日报_" + d + ".pdf";
    }

    private String stripBold(String text) {
        return text.replace("**", "");
    }
}
