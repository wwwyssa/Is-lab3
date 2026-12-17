package service.flat;

import dto.ImportOperationData;
import dto.ImportResult;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import java.util.List;
import model.ImportOperation;
import model.ImportStatus;
import model.UserRole;
import repository.ImportOperationRepository;
import repository.UserRepository;
import service.exception.UnauthorizedException;

@Stateless
public class ImportHistoryService {
    @EJB
    private ImportOperationRepository importOperationRepository;
    @EJB
    private UserRepository userRepository;

    @TransactionAttribute(TransactionAttributeType.MANDATORY)
    public void recordResult(long userId, ImportResult result) {
        importOperationRepository.persist(new ImportOperation(userRepository.getReference(userId),
                result.status, result.createdCount, result.failedCount));
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void recordFailure(long userId) {
        importOperationRepository.persist(new ImportOperation(userRepository.getReference(userId),
                ImportStatus.FAILED, null, 0));
    }

    public List<ImportOperationData> list(long userId) {
        UserRole role = userRepository.findRole(userId);
        if (role == null) {
            throw new UnauthorizedException("Войдите в систему");
        }
        return importOperationRepository.list(role == UserRole.ADMIN ? null : userId);
    }
}
