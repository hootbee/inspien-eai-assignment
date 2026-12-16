package com.inspien.eai.service;

/**
 * IDs are one upper-case letter + 3 digits (A001 ... A999, B001 ... Z999), as the assignment requires.
 * Shared by ORDER_ID and SHIPMENT_ID.
 */
public final class IdGenerator {

    private IdGenerator() {}

    /** @param lastId current max ID in the table, or null when the table is empty */
    public static String nextId(String lastId) {
        if (lastId == null) {
            return "A001";
        }
        if (!lastId.matches("[A-Z]\\d{3}")) {
            throw new IllegalStateException("Unexpected ID format in table: " + lastId);
        }
        char letter = lastId.charAt(0);
        int number = Integer.parseInt(lastId.substring(1));
        if (number < 999) {
            return letter + String.format("%03d", number + 1);
        }
        if (letter == 'Z') {
            throw new IllegalStateException("ID space exhausted after Z999");
        }
        return (char) (letter + 1) + "001";
    }
}
