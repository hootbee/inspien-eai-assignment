package com.inspien.eai;

import com.inspien.eai.controller.OrderController;
import com.inspien.eai.controller.OrderStatusController;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.service.OrderService;
import com.inspien.eai.service.OrderStatusService;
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
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Entry point. Plays the role Spring's container would: creates every object with
 * `new` and passes dependencies through constructors (manual constructor injection).
 *
 *   Interface 1: OrderController -> OrderService -> OrderRepository (ORDER_TB)
 *   Interface 2: scheduler -> ReceiptService -> FtpUploader (FTP)
 *   Interface 3: scheduler -> ShipmentService -> ShipmentRepository (SHIPMENT_TB)
 *   Requirement 4: OrderStatusController -> OrderStatusService (ORDER_TB + FTP + SHIPMENT_TB), logs/error.log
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
        ShipmentRepository shipmentRepository = new ShipmentRepository(applicantKey);
        ShipmentService shipmentService = new ShipmentService(orderDb, shipmentDb, orderRepository, shipmentRepository);
        OrderStatusService statusService = new OrderStatusService(orderDb, shipmentDb, orderRepository, shipmentRepository, ftpUploader, receiptService);

        int port = config.getInt("server.port");
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/orders", new OrderController(orderService));
        server.createContext("/orders/status", new OrderStatusController(statusService)); // longest path wins
        server.start();
        log.info("Applicant " + applicantKey + ": POST http://localhost:" + port + "/orders, GET http://localhost:" + port + "/orders/status");

        // Background jobs (what @Scheduled would do). First run right at startup, then after each fixed delay.
        // One thread: jobs never overlap each other, which keeps ID generation and status updates simple.
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(receiptService::uploadMissing, 0, config.getInt("receipt.interval.seconds"), TimeUnit.SECONDS);
        scheduler.scheduleWithFixedDelay(shipmentService::shipNewOrders, 0, config.getInt("shipment.interval.seconds"), TimeUnit.SECONDS);
    }

    /**
     * Console logging is on by default. Also:
     *   logs/app.log   everything, for tracing one order end to end (grep its ORDER_ID)
     *   logs/error.log warnings and errors only: rejected items, failed uploads, aborted runs
     */
    private static void logToFile() throws Exception {
        Files.createDirectories(Path.of("logs"));
        Logger root = Logger.getLogger("");
        root.addHandler(fileHandler("logs/app.log", Level.ALL));
        root.addHandler(fileHandler("logs/error.log", Level.WARNING));
    }

    private static FileHandler fileHandler(String path, Level level) throws Exception {
        FileHandler handler = new FileHandler(path, true);
        handler.setLevel(level);
        handler.setEncoding("UTF-8");
        handler.setFormatter(new SimpleFormatter());
        return handler;
    }
}
