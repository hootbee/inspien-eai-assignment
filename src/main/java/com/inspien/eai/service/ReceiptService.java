package com.inspien.eai.service;

import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.domain.Order;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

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
public class ReceiptService {

    private static final Logger log = Logger.getLogger(ReceiptService.class.getSimpleName());
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Database orderDb;
    private final OrderRepository orderRepository;
    private final FtpUploader ftpUploader;
    private final String applicantName;

    public ReceiptService(Database orderDb, OrderRepository orderRepository, FtpUploader ftpUploader, String applicantName) {
        this.orderDb = orderDb;
        this.orderRepository = orderRepository;
        this.ftpUploader = ftpUploader;
        this.applicantName = applicantName;
    }

    /**
     * Uploads receipts for every order that has none on the server yet. Background job:
     * never throws, because an uncaught exception would silently stop a scheduled task.
     */
    // ponytail: reads all orders and lists the whole directory each run; fine for hundreds of files,
    // track sent receipts in the DB if this grows to many thousands.
    public void uploadMissing() {
        try {
            List<Order> orders;
            try (Connection conn = orderDb.open()) {
                orders = orderRepository.findAll(conn);
            }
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
                        log.info("RECEIPT " + order.orderId() + " uploaded as " + fileName);
                    } catch (IOException e) {
                        failed++;
                        // ponytail: a transfer cut midway can leave a partial file that this account cannot
                        // overwrite or delete, and the next run would skip it because the name is listed.
                        log.warning("RECEIPT " + order.orderId() + " upload failed, retry next run"
                                + " (if a partial " + fileName + " exists on FTP, check it manually): " + e.getMessage());
                    }
                }
                if (uploaded + failed > 0) {
                    log.info("Receipt run: uploaded " + uploaded + ", failed " + failed);
                }
            }
        } catch (Exception e) {
            log.log(Level.WARNING, "Receipt run aborted, retry next run", e);
        }
    }

    String fileName(Order order) {
        return applicantName + "_" + order.orderId() + ".xml";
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
                """.formatted(esc(o.orderId()), o.createTime() == null ? "" : DATE_TIME.format(o.createTime()),
                DATE_TIME.format(issuedAt), esc(o.userId()), esc(o.itemId()), esc(o.itemName()), esc(o.price()));
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
