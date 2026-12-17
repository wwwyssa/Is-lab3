package repository;

import dto.ImportOperationData;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import java.util.List;
import model.ImportOperation;
import model.User;

@Stateless
public class ImportOperationRepository {
    @PersistenceContext(unitName = "flatsPU")
    private EntityManager entityManager;

    public void persist(ImportOperation operation) {
        entityManager.persist(operation);
    }

    public List<ImportOperationData> list(Long userId) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<ImportOperationData> query = builder.createQuery(ImportOperationData.class);
        Root<ImportOperation> operation = query.from(ImportOperation.class);
        Join<ImportOperation, User> user = operation.join("startedBy");

        query.select(builder.construct(ImportOperationData.class,
                operation.get("id"), user.get("id"), user.get("username"),
                operation.get("status"), operation.get("createdCount"), operation.get("failedCount")));
        if (userId != null) {
            query.where(builder.equal(user.get("id"), userId));
        }
        query.orderBy(builder.desc(operation.get("id")));
        return entityManager.createQuery(query).getResultList();
    }
}
