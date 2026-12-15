package com.inspien.eai.service;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Parses the order XML into HEADER (customer) and ITEM (ordered product) records.
 *
 * The incoming XML has no root element (HEADER and ITEM blocks sit side by side),
 * so it is wrapped in a ROOT element before parsing. Validation and joining are
 * left to OrderService: this class only reads the structure.
 */
@Component
public class OrderXmlParser {

    /** One <HEADER>: customer info. */
    @Getter
    @AllArgsConstructor
    public static class Header {
        private final String userId;
        private final String name;
        private final String address;
    }

    /** One <ITEM>: one ordered item, linked to its HEADER by userId. */
    @Getter
    @AllArgsConstructor
    public static class Item {
        private final String userId;
        private final String itemId;
        private final String itemName;
        private final String price;
    }

    /** Everything in one request. */
    @Getter
    @AllArgsConstructor
    public static class Parsed {
        private final List<Header> headers;
        private final List<Item> items;
    }

    /** @throws IllegalArgumentException when the XML is malformed or has unknown elements */
    public Parsed parse(String xml) {
        String body = xml.replaceFirst("^\\s*<\\?xml[^>]*\\?>", ""); // a declaration cannot sit inside ROOT
        Element root;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // Input comes from outside: forbid DOCTYPE to block XXE (external entity) attacks.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler()); // throw on errors instead of also printing "[Fatal Error]" to stderr
            root = builder.parse(new InputSource(new StringReader("<ROOT>" + body + "</ROOT>")))
                    .getDocumentElement();
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalArgumentException("Invalid order XML: " + e.getMessage(), e);
        }

        List<Header> headers = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (!(children.item(i) instanceof Element e)) {
                continue; // whitespace between blocks
            }
            switch (e.getTagName()) {
                case "HEADER" -> headers.add(new Header(text(e, "USER_ID"), text(e, "NAME"), text(e, "ADDRESS")));
                case "ITEM" -> items.add(new Item(text(e, "USER_ID"), text(e, "ITEM_ID"), text(e, "ITEM_NAME"), text(e, "PRICE")));
                default -> throw new IllegalArgumentException("Unknown element: " + e.getTagName());
            }
        }
        return new Parsed(headers, items);
    }

    /** Trimmed text of the first child element with this tag, or null when missing. */
    private static String text(Element parent, String tag) {
        Node node = parent.getElementsByTagName(tag).item(0);
        return node == null ? null : node.getTextContent().trim();
    }
}
