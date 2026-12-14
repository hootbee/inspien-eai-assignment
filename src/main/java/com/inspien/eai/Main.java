package com.inspien.eai;

import java.util.logging.Logger;

/**
 * Entry point. Plays the role Spring's container would: creates every object with
 * `new` and passes dependencies through constructors (manual constructor injection).
 *
 *   Interface 1: OrderController -> OrderService -> OrderRepository (ORDER_TB)
 *   Interface 2: OrderService -> ReceiptService -> FtpUploader (FTP)
 *   Interface 3: ShipmentScheduler -> ShipmentService -> ShipmentRepository (SHIPMENT_TB)
 */
public class Main {

    private static final Logger log = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) throws Exception {
        Config config = Config.load();
        log.info("Starting EAI app for applicant " + config.get("applicant.key"));

        // TODO wire: repositories -> services -> controller / scheduler, then start them
    }
}
