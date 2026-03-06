package com.asm.service;

import com.asm.entity.Finding;
import com.asm.entity.Scan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

@Service
@Slf4j
public class NotificationService {

    @Value("${app.discord-webhook-url:}")
    private String discordWebhookUrl;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:}")
    private String mailFrom;

    @Value("${app.mail.to:}")
    private String mailTo;

    private JavaMailSender mailSender;

    public NotificationService(
            @org.springframework.beans.factory.annotation.Value("${app.discord-webhook-url:}") String discordWebhookUrl,
            @org.springframework.beans.factory.annotation.Value("${app.mail.enabled:false}") boolean mailEnabled,
            @org.springframework.beans.factory.annotation.Value("${app.mail.from:}") String mailFrom,
            @org.springframework.beans.factory.annotation.Value("${app.mail.to:}") String mailTo,
            @org.springframework.beans.factory.annotation.Autowired(required = false) JavaMailSender mailSender) {
        this.discordWebhookUrl = discordWebhookUrl;
        this.mailEnabled = mailEnabled;
        this.mailFrom = mailFrom;
        this.mailTo = mailTo;
        this.mailSender = mailSender;
    }

    @Async
    public void notifyOnHighSeverity(Scan scan, List<Finding> findings) {
        List<Finding> critical = findings.stream()
            .filter(f -> f.getSeverity() == Finding.Severity.CRITICAL || f.getSeverity() == Finding.Severity.HIGH)
            .toList();

        if (critical.isEmpty()) return;

        String hostname = scan.getDomain().getHostname();
        String message = buildMessage(hostname, scan.getId(), critical);

        sendDiscord(message);
        if (mailEnabled) sendEmail(hostname, scan.getId(), message);
    }

    private String buildMessage(String hostname, Long scanId, List<Finding> criticalFindings) {
        StringBuilder sb = new StringBuilder();
        sb.append("🚨 **ASM Alert** - Scan #").append(scanId).append(" for `").append(hostname).append("`\n");
        sb.append("Found ").append(criticalFindings.size()).append(" HIGH/CRITICAL finding(s):\n");
        for (Finding f : criticalFindings) {
            sb.append("• [").append(f.getSeverity()).append("] ").append(f.getTitle()).append("\n");
        }
        return sb.toString();
    }

    private void sendDiscord(String message) {
        if (discordWebhookUrl == null || discordWebhookUrl.isBlank()) return;

        try {
            String json = "{\"content\": " + escapeJson(message) + "}";
            HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(discordWebhookUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(10))
                .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Discord notification sent, status: {}", response.statusCode());
        } catch (Exception e) {
            log.error("Failed to send Discord notification: {}", e.getMessage());
        }
    }

    private void sendEmail(String hostname, Long scanId, String message) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailFrom);
            msg.setTo(mailTo);
            msg.setSubject("ASM Alert - High/Critical findings for " + hostname + " (Scan #" + scanId + ")");
            msg.setText(message);
            if (mailSender != null) {
                mailSender.send(msg);
                log.info("Email notification sent to {}", mailTo);
            } else {
                log.warn("Email notification skipped: JavaMailSender is not configured");
            }
        } catch (Exception e) {
            log.error("Failed to send email notification: {}", e.getMessage());
        }
    }

    private String escapeJson(String text) {
        return "\"" + text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t") + "\"";
    }
}
