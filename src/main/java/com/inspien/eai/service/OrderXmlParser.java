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

@Component
public class OrderXmlParser {

    @Getter
    @AllArgsConstructor
    public static class Header {
        private final String userId;
        private final String name;
        private final String address;
    }

    @Getter
    @AllArgsConstructor
    public static class Item {
        private final String userId;
        private final String itemId;
        private final String itemName;
        private final String price;
    }

    @Getter
    @AllArgsConstructor
    public static class Parsed {
        private final List<Header> headers;
        private final List<Item> items;
    }

    public Parsed parse(String xml) {
        String body = xml.replaceFirst("^\\s*<\\?xml[^>]*\\?>", "");
        Element root;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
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
                continue;
            }
            switch (e.getTagName()) {
                case "HEADER" -> headers.add(new Header(text(e, "USER_ID"), text(e, "NAME"), text(e, "ADDRESS")));
                case "ITEM" -> items.add(new Item(text(e, "USER_ID"), text(e, "ITEM_ID"), text(e, "ITEM_NAME"), text(e, "PRICE")));
                default -> throw new IllegalArgumentException("Unknown element: " + e.getTagName());
            }
        }
        return new Parsed(headers, items);
    }

    private static String text(Element parent, String tag) {
        Node node = parent.getElementsByTagName(tag).item(0);
        return node == null ? null : node.getTextContent().trim();
    }
}
