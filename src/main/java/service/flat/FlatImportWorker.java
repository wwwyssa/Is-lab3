package service.flat;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import service.auth.JwtService.Identity;
import service.exception.BadRequestException;

@Stateless
public class FlatImportWorker {
    @EJB
    private FlatService flatService;
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void create(FlatXmlParser.ParsedFlat record, Identity identity) {
        if (record.error() != null) {
            throw new BadRequestException(record.error());
        }
        flatService.create(record.request(), identity);
    }
}
