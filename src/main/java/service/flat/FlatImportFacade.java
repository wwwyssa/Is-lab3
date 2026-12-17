package service.flat;

import dto.ImportResult;
import dto.ImportResult.RecordError;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.auth.JwtService.Identity;
import service.exception.BadRequestException;
import service.exception.ConflictException;

@Stateless
public class FlatImportFacade {
    private static final Logger LOG = Logger.getLogger(FlatImportFacade.class.getName());
    private final FlatXmlParser parser = new FlatXmlParser();

    @EJB
    private FlatImportWorker importWorker;
    @EJB
    private ImportHistoryService importHistoryService;

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public ImportResult importFile(InputStream file, Identity identity) {
        List<FlatXmlParser.ParsedFlat> records = parser.parse(file);
        List<RecordError> errors = new ArrayList<>();
        int createdCount = 0;
        for (FlatXmlParser.ParsedFlat record : records) {
            try {
                importWorker.create(record, identity);
                createdCount++;
            } catch (RuntimeException exception) {
                errors.add(new RecordError(record.number(), errorMessage(exception)));
            }
        }
        ImportResult result = new ImportResult(createdCount, errors);
        importHistoryService.recordResult(identity.userId(), result);
        return result;
    }

    private String errorMessage(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof BadRequestException || cause instanceof ConflictException) {
                return cause.getMessage();
            }
            if (cause instanceof SQLException sql && ("40001".equals(sql.getSQLState())
                    || "40P01".equals(sql.getSQLState()))) {
                return "Конфликт параллельных изменений. Повторите импорт этой записи.";
            }
        }
        LOG.log(Level.WARNING, "Import record transaction failed", exception);
        return "Не удалось сохранить квартиру. Транзакция записи отменена.";
    }
}
// че будет если REQUIRES_NEW упадет с таймаутом 
