package dto;

import java.util.List;
import model.ImportStatus;

public class ImportResult {
    public final ImportStatus status;
    public final int createdCount;
    public final int failedCount;
    public final List<RecordError> errors;

    public ImportResult(int createdCount, List<RecordError> errors) {
        this.createdCount = createdCount;
        this.errors = List.copyOf(errors);
        this.failedCount = errors.size();
        this.status = createdCount == 0 ? ImportStatus.FAILED
                : errors.isEmpty() ? ImportStatus.SUCCESS : ImportStatus.PARTIAL;
    }

    public static class RecordError {
        public final int recordNumber;
        public final String message;

        public RecordError(int recordNumber, String message) {
            this.recordNumber = recordNumber;
            this.message = message;
        }
    }
}
