package service.flat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import service.exception.BadRequestException;

import static org.junit.jupiter.api.Assertions.*;

class FlatXmlParserTest {
    private final FlatXmlParser parser = new FlatXmlParser();

    private java.util.List<FlatXmlParser.ParsedFlat> parse(String xml) {
        return parser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void invalidNumberDoesNotHideFollowingRecord() {
        var records = parse("<flats><flat><name>first</name></flat>"
                + "<flat><area>abc</area><price>100</price></flat>"
                + "<flat><name>last</name><area>50</area></flat></flats>");
        assertEquals(3, records.size());
        assertNull(records.get(0).error());
        assertEquals(2, records.get(1).number());
        assertTrue(records.get(1).error().contains("flat[2].area"));
        assertNull(records.get(1).request());
        assertEquals("last", records.get(2).request().name);
        assertEquals(50L, records.get(2).request().area);
    }

    @Test
    void invalidRecordShapesAreIsolated() {
        var records = parse("""
                <flats>
                    <flat><name>a</name><name>b</name></flat>
                    <flat><coordinates><z>3</z></coordinates></flat>
                    <flat><balcony>yes</balcony></flat>
                    <flat><name><nested/></name></flat>
                    <flat unexpected="true"><name>a</name></flat>
                    <flat><view>UNKNOWN</view></flat>
                    <flat><house><year>bad</year></house></flat>
                    <flat><name>valid</name></flat>
                </flats>
                """);
        assertEquals(8, records.size());
        for (int i = 0; i < 7; i++) assertNotNull(records.get(i).error());
        assertEquals("valid", records.get(7).request().name);
    }

    @Test
    void nestedObjectsAndOptionalValuesAreRead() {
        var flat = parse("""
                <flats><flat><name>Квартира</name><area>45</area><price>100</price>
                    <view>PARK</view><balcony>false</balcony>
                    <coordinates><x>1.5</x><y>249</y></coordinates>
                    <house><name>Дом</name><year>2020</year><numberOfFloors>5</numberOfFloors></house>
                </flat></flats>
                """).get(0).request();
        assertEquals("Квартира", flat.name);
        assertEquals(1.5f, flat.x);
        assertEquals(249f, flat.y);
        assertEquals(2020L, flat.house.year);
        assertEquals(5, flat.house.numberOfFloors);
        assertEquals(false, flat.balcony);
        assertNull(flat.transport);
    }

    @Test
    void malformedDocumentAndInvalidContainersAreRejected() {
        for (String xml : new String[] {
                "<flats><flat><name>valid</name></flat><flat></flats>",
                "<flats><flat/></flats><extra/>", "<flats/>", "<wrong/>",
                "<flats><flat/><wrong/></flats>", "<flats>unexpected<flat/></flats>"
        }) {
            assertThrows(BadRequestException.class, () -> parse(xml), xml);
        }
    }

    @Test
    void dtdAndExternalEntitiesAreRejected() {
        assertThrows(BadRequestException.class, () -> parse("""
                <!DOCTYPE flats [<!ENTITY secret SYSTEM "file:///nonexistent">]>
                <flats><flat><name>&secret;</name></flat></flats>
                """));
    }
}
