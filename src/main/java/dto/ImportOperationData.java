package dto;

import model.ImportStatus;

public class ImportOperationData {
    public final Long id;
    public final Long userId;
    public final String username;
    public final ImportStatus status;
    public final Integer createdCount;
    public final int failedCount;

    public ImportOperationData(Long id, Long userId, String username, ImportStatus status, Integer createdCount, int failedCount) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.status = status;
        this.createdCount = createdCount;
        this.failedCount = failedCount;
    }
}
