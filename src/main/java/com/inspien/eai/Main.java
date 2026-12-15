package com.inspien.eai;

import com.inspien.eai.controller.OrderController;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.service.OrderService;
import com.inspien.eai.service.ReceiptService;
import com.inspien.eai.service.ShipmentService;
import com.inspien.eai.service.OrderXmlParser;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Entry point. Plays the role Spring's container would: creates every object with
 * `new` and passes dependencies through constructors (manual constructor injection).
 *
 *   Interface 1: OrderController -> OrderService -> OrderRepository (ORDER_TB)
 *   Interface 2: scheduler -> ReceiptService -> FtpUploader (FTP)
 *   Interface 3: scheduler -> ShipmentService -> ShipmentRepository (SHIPMENT_TB)
 */
public class Main {

    static {
        // One line per log record: "2026-12-14 20:43:00 INFO OrderService - message". Must run before any Logger exists.
        System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tF %1$tT %4$s %3$s - %5$s%6$s%n");
    }

    private static final Logger log = Logger.getLogger(Main.class.getSimpleName());

    public static void main(String[] args) throws Exception {
        logToFile();
        Config config = Config.load();
        String applicantKey = config.get("applicant.key");

        Database orderDb = new Database(config.get("order.db.url"), config.get("order.db.user"), config.get("order.db.password"));
        OrderRepository orderRepository = new OrderRepository(applicantKey);
        OrderService orderService = new OrderService(orderDb, orderRepository, new OrderXmlParser());

        FtpUploader ftpUploader = new FtpUploader(config.get("ftp.host"), config.getInt("ftp.port"),
                config.get("ftp.user"), config.get("ftp.password"), config.get("ftp.dir"));
        ReceiptService receiptService = new ReceiptService(orderDb, orderRepository, ftpUploader, config.get("applicant.name"));

        Database shipmentDb = new Database(config.get("shipment.db.url"), config.get("shipment.db.user"), config.get("shipment.db.password"));
        ShipmentService shipmentService = new ShipmentService(orderDb, shipmentDb, orderRepository, new ShipmentRepository(applicantKey));

        int port = config.getInt("server.port");
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/orders", new OrderController(orderService));
        server.start();
        log.info("Applicant " + applicantKey + ": listening on http://localhost:" + port + "/orders");

        // Background jobs (what @Scheduled would do). First run right at startup, then after each fixed delay.
        // One thread: jobs never overlap each other, which keeps ID generation and status updates simple.
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(receiptService::uploadMissing, 0, config.getInt("receipt.interval.seconds"), TimeUnit.SECONDS);
        scheduler.scheduleWithFixedDelay(shipmentService::shipNewOrders, 0, config.getInt("shipment.interval.seconds"), TimeUnit.SECONDS);
    }

    /** Console logging is on by default; also keep everything in logs/app.log for tracing. */
    private static void logToFile() throws Exception {
        Files.createDirectories(Path.of("logs"));
        FileHandler file = new FileHandler("logs/app.log", true);
        file.setEncoding("UTF-8");
        file.setFormatter(new SimpleFormatter());
        Logger.getLogger("").addHandler(file);
    }
}
