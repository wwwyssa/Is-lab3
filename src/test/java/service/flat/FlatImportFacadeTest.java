package service.flat;

import dto.ImportResult;
import jakarta.ejb.EJBException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import model.ImportStatus;
import org.junit.jupiter.api.Test;
import service.auth.JwtService.Identity;
import service.exception.BadRequestException;
import service.exception.ConflictException;

import static org.junit.jupiter.api.Assertions.*;

class FlatImportFacadeTest {
    private final List<String> attempted = new ArrayList<>();
    private ImportResult recorded;

    private FlatImportFacade facade() throws Exception {
        FlatImportFacade facade = new FlatImportFacade();
        var workerField = FlatImportFacade.class.getDeclaredField("importWorker");
        workerField.setAccessible(true);
        workerField.set(facade, new FlatImportWorker() {
            @Override
            public void create(FlatXmlParser.ParsedFlat record, Identity identity) {
                if (record.error() != null) {
                    throw new BadRequestException(record.error());
                }
                String name = record.request().name;
                attempted.add(name);
                if ("invalid".equals(name)) throw new BadRequestException("invalid house");
                if ("duplicate".equals(name)) {
                    throw new EJBException(new ConflictException("duplicate flat"));
                }
            }
        });
        var historyField = FlatImportFacade.class.getDeclaredField("importHistoryService");
        historyField.setAccessible(true);
        historyField.set(facade, new ImportHistoryService() {
            @Override
            public void recordResult(long userId, ImportResult result) { recorded = result; }
        });
        return facade;
    }

    private ImportResult run(String xml) throws Exception {
        return facade().importFile(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                new Identity(1L, "tester", Long.MAX_VALUE));
    }

    @Test
    void continuesAfterParsingValidationAndTransactionErrors() throws Exception {
        var result = run("""
                <flats>
                    <flat><name>first</name></flat>
                    <flat><area>abc</area></flat>
                    <flat><name>invalid</name></flat>
                    <flat><name>duplicate</name></flat>
                    <flat><name>last</name></flat>
                </flats>
                """);
        assertEquals(List.of("first", "invalid", "duplicate", "last"), attempted);
        assertEquals(ImportStatus.PARTIAL, result.status);
        assertEquals(2, result.createdCount);
        assertEquals(3, result.failedCount);
        assertEquals(List.of(2, 3, 4), result.errors.stream().map(e -> e.recordNumber).toList());
        assertEquals("duplicate flat", result.errors.get(2).message);
        assertSame(result, recorded);
    }

    @Test
    void allInvalidRecordsHaveFailedStatus() throws Exception {
        var result = run("<flats><flat><name>invalid</name></flat><flat><area>abc</area></flat></flats>");
        assertEquals(ImportStatus.FAILED, result.status);
        assertEquals(0, result.createdCount);
        assertEquals(2, result.failedCount);
        assertSame(result, recorded);
    }

    @Test
    void validFileHasSuccessStatus() throws Exception {
        var result = run("<flats><flat><name>first</name></flat><flat><name>last</name></flat></flats>");
        assertEquals(ImportStatus.SUCCESS, result.status);
        assertEquals(2, result.createdCount);
        assertTrue(result.errors.isEmpty());
        assertSame(result, recorded);
    }

    @Test
    void malformedXmlDoesNotStartRecordTransactions() throws Exception {
        assertThrows(BadRequestException.class,
                () -> run("<flats><flat><name>first</name></flat><flat></flats>"));
        assertTrue(attempted.isEmpty());
        assertNull(recorded);
    }
}
