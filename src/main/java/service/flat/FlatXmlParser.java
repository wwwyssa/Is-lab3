package service.flat;

import dto.FlatRequest;
import dto.HouseRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import model.Transport;
import model.View;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;
import service.exception.BadRequestException;

public final class FlatXmlParser {
    public record ParsedFlat(int number, FlatRequest request, String error) { }

    public List<ParsedFlat> parse(InputStream input) {
        Element root = readDocument(input);
        if (!elementName(root).equals("flats")) {
            throw new BadRequestException("Ожидался корневой элемент <flats>");
        }
        List<ParsedFlat> records = new ArrayList<>();
        for (Element element : children(root)) {
            if (!element.getLocalName().equals("flat")) {
                throw new BadRequestException("В <flats> допустимы только записи <flat>");
            }
            int number = records.size() + 1;
            try {
                elementName(element);
                records.add(new ParsedFlat(number, readFlat(element, "flat[" + number + "]"), null));
            } catch (BadRequestException exception) {
                records.add(new ParsedFlat(number, null, exception.getMessage()));
            }
        }
        if (records.isEmpty()) {
            throw new BadRequestException("Файл должен содержать хотя бы одну запись <flat>");
        }
        return records;
    }

    private Element readDocument(InputStream input) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException exception) throws SAXException { throw exception; }
                @Override
                public void fatalError(SAXParseException exception) throws SAXException { throw exception; }
            });
            return builder.parse(input).getDocumentElement();
        } catch (SAXParseException exception) {
            throw new BadRequestException("Некорректный XML (строка %d, столбец %d)"
                    .formatted(exception.getLineNumber(), exception.getColumnNumber()));
        } catch (SAXException | IOException exception) {
            throw new BadRequestException("Не удалось прочитать XML-файл");
        } catch (ParserConfigurationException exception) {
            throw new IllegalStateException("Не удалось настроить XML-парсер", exception);
        }
    }

    private FlatRequest readFlat(Element element, String path) {
        FlatRequest flat = new FlatRequest();
        Set<String> seen = new HashSet<>();
        for (Element field : children(element)) {
            String name = fieldName(field, seen, path);
            switch (name) {
                case "name" -> flat.name = text(field);
                case "area" -> flat.area = readValue(field, path, Long::valueOf);
                case "price" -> flat.price = readValue(field, path, Double::valueOf);
                case "balcony" -> flat.balcony = readValue(field, path, FlatXmlParser::parseBoolean);
                case "timeToMetroOnFoot" -> flat.timeToMetroOnFoot = readValue(field, path, Float::valueOf);
                case "numberOfRooms" -> flat.numberOfRooms = readValue(field, path, Integer::valueOf);
                case "furniture" -> flat.furniture = readValue(field, path, FlatXmlParser::parseBoolean);
                case "view" -> flat.view = readValue(field, path, View::valueOf);
                case "transport" -> flat.transport = readValue(field, path, Transport::valueOf);
                case "coordinates" -> readCoordinates(field, flat, path + ".coordinates");
                case "house" -> flat.house = readHouse(field, path + ".house");
                default -> throw new BadRequestException("Неизвестное поле " + path + "." + name);
            }
        }
        return flat;
    }

    private void readCoordinates(Element element, FlatRequest flat, String path) {
        Set<String> seen = new HashSet<>();
        for (Element field : children(element)) {
            String name = fieldName(field, seen, path);
            switch (name) {
                case "x" -> flat.x = readValue(field, path, Float::valueOf);
                case "y" -> flat.y = readValue(field, path, Float::valueOf);
                default -> throw new BadRequestException("Неизвестное поле " + path + "." + name);
            }
        }
    }

    private HouseRequest readHouse(Element element, String path) {
        HouseRequest house = new HouseRequest();
        Set<String> seen = new HashSet<>();
        for (Element field : children(element)) {
            String name = fieldName(field, seen, path);
            switch (name) {
                case "name" -> house.name = text(field);
                case "year" -> house.year = readValue(field, path, Long::valueOf);
                case "numberOfFloors" -> house.numberOfFloors = readValue(field, path, Integer::valueOf);
                default -> throw new BadRequestException("Неизвестное поле " + path + "." + name);
            }
        }
        return house;
    }

    private List<Element> children(Element element) {
        List<Element> elements = new ArrayList<>();
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                elements.add(child);
            } else if ((node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE)
                    && !node.getNodeValue().isBlank()) {
                throw new BadRequestException("В <" + element.getTagName() + "> ожидались вложенные элементы");
            }
        }
        return elements;
    }

    private String text(Element element) {
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element) {
                throw new BadRequestException("Поле " + element.getTagName() + " не должно содержать вложенные элементы");
            }
        }
        return element.getTextContent();
    }

    private String fieldName(Element element, Set<String> seen, String path) {
        String name = elementName(element);
        if (!seen.add(name)) {
            throw new BadRequestException("Повторяющееся поле " + path + "." + name);
        }
        return name;
    }

    private String elementName(Element element) {
        if (element.getNamespaceURI() != null || element.hasAttributes()) {
            throw new BadRequestException("Пространства имён и атрибуты в элементах импорта не поддерживаются");
        }
        return element.getTagName();
    }

    private <T> T readValue(Element element, String path, Function<String, T> convert) {
        String value = text(element).strip();
        try {
            return convert.apply(value);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Некорректное значение поля " + path + "." + element.getTagName());
        }
    }

    private static Boolean parseBoolean(String text) {
        return switch (text) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }
}
