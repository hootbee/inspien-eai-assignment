package com.inspien.eai.service;

import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.config.ApplicantProperties;
import com.inspien.eai.domain.Order;
import com.inspien.eai.repository.OrderRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptService {

    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OrderRepository orderRepository;
    private final FtpUploader ftpUploader;
    private final ApplicantProperties applicant;

    @Scheduled(initialDelay = 0, fixedDelayString = "${receipt.interval.seconds}", timeUnit = TimeUnit.SECONDS)
    public void uploadMissingReceipts() throws IOException {
        List<Order> orders = orderRepository.findByApplicantKeyOrderByOrderId(applicant.getKey());
        try (FtpUploader.Session ftp = ftpUploader.open()) {
            Set<String> existing = ftp.listFileNames();
            int uploaded = 0;
            int failed = 0;
            for (Order order : orders) {
                String fileName = fileName(order);
                if (existing.contains(fileName)) {
                    continue;
                }
                try {
                    ftp.upload(fileName, toReceiptXml(order, LocalDateTime.now()));
                    uploaded++;
                    log.info("RECEIPT {} uploaded as {}", order.getOrderId(), fileName);
                } catch (IOException e) {
                    failed++;
                    log.warn("RECEIPT {} upload failed, retry next run (if a partial {} exists on FTP, check it manually): {}",
                            order.getOrderId(), fileName, e.getMessage());
                }
            }
            if (uploaded + failed > 0) {
                log.info("Receipt run: uploaded {}, failed {}", uploaded, failed);
            }
        }
    }

    String fileName(Order order) {
        return applicant.getName() + "_" + order.getOrderId() + ".xml";
    }

    static byte[] toReceiptXml(Order o, LocalDateTime issuedAt) {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <RECEIPT>
                    <ORDER_ID>%s</ORDER_ID>
                    <ORDER_DATE>%s</ORDER_DATE>
                    <ISSUE_DATE>%s</ISSUE_DATE>
                    <USER_ID>%s</USER_ID>
                    <ITEM_ID>%s</ITEM_ID>
                    <ITEM_NAME>%s</ITEM_NAME>
                    <PRICE>%s</PRICE>
                </RECEIPT>
                """.formatted(escapeXml(o.getOrderId()), o.getCreateTime() == null ? "" : DATE_TIME.format(o.getCreateTime()),
                DATE_TIME.format(issuedAt), escapeXml(o.getUserId()), escapeXml(o.getItemId()), escapeXml(o.getItemName()), escapeXml(o.getPrice()));
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static String escapeXml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
