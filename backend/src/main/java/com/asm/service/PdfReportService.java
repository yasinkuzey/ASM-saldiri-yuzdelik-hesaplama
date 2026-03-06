package com.asm.service;

import com.asm.entity.Finding;
import com.asm.entity.Port;
import com.asm.entity.Scan;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.*;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfReportService {

    private final ScoreCalculator scoreCalculator;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Severity colors
    private static final Map<String, DeviceRgb> SEVERITY_COLORS = Map.of(
        "CRITICAL", new DeviceRgb(200, 0, 0),
        "HIGH",     new DeviceRgb(230, 80, 0),
        "MEDIUM",   new DeviceRgb(230, 160, 0),
        "LOW",      new DeviceRgb(0, 128, 0)
    );

    public byte[] generateReport(Scan scan, List<Finding> findings, List<Port> ports) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
             Document doc = new Document(pdf)) {

            PdfFont bold = PdfFontFactory.createFont("Helvetica-Bold");
            PdfFont regular = PdfFontFactory.createFont("Helvetica");

            // Title
            doc.add(new Paragraph("Attack Surface Monitor (ASM)")
                .setFont(bold).setFontSize(24)
                .setTextAlignment(TextAlignment.CENTER)
                .setFontColor(new DeviceRgb(30, 60, 120)));

            doc.add(new Paragraph("Güvenlik Tarama Raporu")
                .setFont(regular).setFontSize(16)
                .setTextAlignment(TextAlignment.CENTER)
                .setFontColor(ColorConstants.DARK_GRAY));

            doc.add(new LineSeparator(new com.itextpdf.kernel.pdf.canvas.draw.SolidLine()));
            doc.add(new Paragraph("\n"));

            // Scan details
            doc.add(new Paragraph("Tarama Detayları").setFont(bold).setFontSize(14));
            Table infoTable = new Table(UnitValue.createPercentArray(new float[]{30, 70})).useAllAvailableWidth();
            addRow(infoTable, "Tarama No", scan.getId().toString(), regular);
            addRow(infoTable, "Alan Adı", scan.getDomain().getHostname(), regular);
            addRow(infoTable, "Durum", translateStatus(scan.getStatus()), regular);
            addRow(infoTable, "Başlangıç", scan.getStartedAt() != null ? scan.getStartedAt().format(FMT) : "N/A", regular);
            addRow(infoTable, "Bitiş", scan.getFinishedAt() != null ? scan.getFinishedAt().format(FMT) : "N/A", regular);
            doc.add(infoTable);
            doc.add(new Paragraph("\n"));

            // Score
            int score = scoreCalculator.calculate(scan.getDomain().getClassification(), findings);
            DeviceRgb scoreColor = score >= 80 ? new DeviceRgb(0, 128, 0) :
                                   score >= 50 ? new DeviceRgb(230, 160, 0) :
                                                 new DeviceRgb(200, 0, 0);
            doc.add(new Paragraph("Güvenlik Skoru: " + score + "/100")
                .setFont(bold).setFontSize(18)
                .setFontColor(scoreColor));
            doc.add(new Paragraph("\n"));

            // Findings summary
            doc.add(new Paragraph("Bulgu Özeti").setFont(bold).setFontSize(14));
            long critical = findings.stream().filter(f -> f.getSeverity() == Finding.Severity.CRITICAL).count();
            long high     = findings.stream().filter(f -> f.getSeverity() == Finding.Severity.HIGH).count();
            long medium   = findings.stream().filter(f -> f.getSeverity() == Finding.Severity.MEDIUM).count();
            long low      = findings.stream().filter(f -> f.getSeverity() == Finding.Severity.LOW).count();

            Table summaryTable = new Table(UnitValue.createPercentArray(new float[]{25, 25, 25, 25})).useAllAvailableWidth();
            addHeaderCell(summaryTable, "KRİTİK (" + critical + ")", SEVERITY_COLORS.get("CRITICAL"));
            addHeaderCell(summaryTable, "YÜKSEK (" + high + ")", SEVERITY_COLORS.get("HIGH"));
            addHeaderCell(summaryTable, "ORTA (" + medium + ")", SEVERITY_COLORS.get("MEDIUM"));
            addHeaderCell(summaryTable, "DÜŞÜK (" + low + ")", SEVERITY_COLORS.get("LOW"));
            doc.add(summaryTable);
            doc.add(new Paragraph("\n"));

            // Findings detail
            if (!findings.isEmpty()) {
                doc.add(new Paragraph("Bulgu Detayları").setFont(bold).setFontSize(14));

                for (Finding f : findings) {
                    DeviceRgb color = SEVERITY_COLORS.getOrDefault(f.getSeverity().name(), new DeviceRgb(100,100,100));
                    doc.add(new Paragraph("[" + translateSeverity(f.getSeverity()) + "] " + f.getTitle())
                        .setFont(bold).setFontSize(11).setFontColor(color));

                    if (f.getEvidence() != null && !f.getEvidence().isBlank()) {
                        doc.add(new Paragraph("Kanıt (Evidence): " + f.getEvidence())
                            .setFont(regular).setFontSize(10).setFontColor(ColorConstants.DARK_GRAY));
                    }
                    if (f.getRecommendation() != null && !f.getRecommendation().isBlank()) {
                        doc.add(new Paragraph("Öneri (Recommendation): " + f.getRecommendation())
                            .setFont(regular).setFontSize(10));
                    }
                    doc.add(new Paragraph(" "));
                }
            }

            // Open Ports
            if (ports != null && !ports.isEmpty()) {
                doc.add(new Paragraph("Açık Portlar").setFont(bold).setFontSize(14));
                Table portTable = new Table(UnitValue.createPercentArray(new float[]{15, 15, 20, 50})).useAllAvailableWidth();
                portTable.addHeaderCell(new Cell().add(new Paragraph("Port").setFont(bold)));
                portTable.addHeaderCell(new Cell().add(new Paragraph("Protokol").setFont(bold)));
                portTable.addHeaderCell(new Cell().add(new Paragraph("Servis").setFont(bold)));
                portTable.addHeaderCell(new Cell().add(new Paragraph("Banner").setFont(bold)));
                for (Port p : ports) {
                    portTable.addCell(String.valueOf(p.getPort()));
                    portTable.addCell(p.getProtocol() != null ? p.getProtocol() : "");
                    portTable.addCell(p.getService() != null ? p.getService() : "");
                    portTable.addCell(p.getBanner() != null ? p.getBanner() : "");
                }
                doc.add(portTable);
            }

            // Footer
            doc.add(new Paragraph("\n\nAttack Surface Monitor (ASM) tarafından otomatik oluşturuldu")
                .setFont(regular).setFontSize(8)
                .setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.CENTER));

        } catch (IOException e) {
            log.error("Failed to generate PDF: {}", e.getMessage());
            throw new RuntimeException("PDF generation failed", e);
        }

        return baos.toByteArray();
    }

    private String translateStatus(Scan.ScanStatus status) {
        if (status == null) return "Bilinmiyor";
        return switch (status) {
            case QUEUED -> "SIRADA";
            case RUNNING -> "TARANIYOR";
            case DONE -> "TAMAMLANDI";
            case FAILED -> "BAŞARISIZ";
        };
    }

    private String translateSeverity(Finding.Severity severity) {
        if (severity == null) return "Bilinmiyor";
        return switch (severity) {
            case LOW -> "DÜŞÜK";
            case MEDIUM -> "ORTA";
            case HIGH -> "YÜKSEK";
            case CRITICAL -> "KRİTİK";
        };
    }

    private void addRow(Table table, String key, String value, PdfFont regular) {
        table.addCell(new Cell().add(new Paragraph(key).setFont(regular).setFontSize(10).setBold()));
        table.addCell(new Cell().add(new Paragraph(value).setFont(regular).setFontSize(10)));
    }

    private void addHeaderCell(Table table, String text, DeviceRgb color) {
        table.addHeaderCell(new Cell()
            .add(new Paragraph(text).setFontColor(ColorConstants.WHITE).setBold())
            .setBackgroundColor(color)
            .setTextAlignment(TextAlignment.CENTER));
    }

}
