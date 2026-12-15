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

/**
 * Interface 2: one receipt XML file per order, uploaded to the accounting FTP server.
 *
 * Runs as a periodic job, decoupled from order receipt: an FTP outage never slows down
 * or fails the order API, and missed receipts are simply sent on the next run.
 *
 * The FTP listing is the record of what was sent. Each order has a fixed file name
 * ({applicant name}_{ORDER_ID}.xml), so an order whose file is already listed is skipped.
 * That keeps the job safe to repeat without needing a status column or overwrite rights.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OrderRepository orderRepository;
    private final FtpUploader ftpUploader;
    private final ApplicantProperties applicant;

    /**
     * Uploads receipts for every order that has none on the server yet.
     * Right at startup, then receipt.interval.seconds after each run ends. If a run throws,
     * Spring logs the error (into error.log) and still runs the job again next time.
     */
    // ponytail: reads all orders and lists the whole directory each run; fine for hundreds of files,
    // track sent receipts in the DB if this grows to many thousands.
    @Scheduled(initialDelay = 0, fixedDelayString = "${receipt.interval.seconds}", timeUnit = TimeUnit.SECONDS)
    public void uploadMissing() throws IOException {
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
                    ftp.upload(fileName, render(order, LocalDateTime.now()));
                    uploaded++;
                    log.info("RECEIPT {} uploaded as {}", order.getOrderId(), fileName);
                } catch (IOException e) {
                    failed++;
                    // ponytail: a transfer cut midway can leave a partial file that this account cannot
                    // overwrite or delete, and the next run would skip it because the name is listed.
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

    /**
     * DB row -> receipt XML with only what accounting needs: which order, when, who (USER_ID),
     * what, how much. NAME and ADDRESS stay out on purpose (personal data accounting does not need).
     * UTF-8, declared in the file so the reader decodes it correctly.
     */
    static byte[] render(Order o, LocalDateTime issuedAt) {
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
                """.formatted(esc(o.getOrderId()), o.getCreateTime() == null ? "" : DATE_TIME.format(o.getCreateTime()),
                DATE_TIME.format(issuedAt), esc(o.getUserId()), esc(o.getItemId()), esc(o.getItemName()), esc(o.getPrice()));
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
