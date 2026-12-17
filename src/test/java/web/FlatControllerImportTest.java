package web;

import jakarta.ejb.EJBException;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.SecurityContext;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import service.auth.JwtService.Identity;
import service.exception.BadRequestException;
import service.flat.FlatImportFacade;
import service.flat.ImportHistoryService;

import static org.junit.jupiter.api.Assertions.*;

class FlatControllerImportTest {
    @Test
    void recordsFailureAfterFacadeErrorsIncludingCommitFailure() throws Exception {
        for (RuntimeException failure : new RuntimeException[] {
                new BadRequestException("Некорректный XML"),
                new EJBException("Commit failed")
        }) {
            FlatController controller = new FlatController();
            var facadeField = FlatController.class.getDeclaredField("flatImportFacade");
            facadeField.setAccessible(true);
            facadeField.set(controller, new FlatImportFacade() {
                @Override
                public dto.ImportResult importFile(InputStream file, Identity identity) {
                    throw failure;
                }
            });
            long[] failedUser = { 0 };
            var historyField = FlatController.class.getDeclaredField("importHistoryService");
            historyField.setAccessible(true);
            historyField.set(controller, new ImportHistoryService() {
                @Override
                public void recordFailure(long userId) {
                    assertEquals(0, failedUser[0]);
                    failedUser[0] = userId;
                }
            });
            AtomicBoolean closed = new AtomicBoolean();
            InputStream stream = new ByteArrayInputStream(new byte[0]) {
                @Override
                public void close() { closed.set(true); }
            };
            EntityPart part = (EntityPart) Proxy.newProxyInstance(EntityPart.class.getClassLoader(),
                    new Class<?>[] { EntityPart.class }, (proxy, method, args) -> {
                        if (method.getName().equals("getContent")) return stream;
                        throw new UnsupportedOperationException(method.getName());
                    });
            SecurityContext security = (SecurityContext) Proxy.newProxyInstance(SecurityContext.class.getClassLoader(),
                    new Class<?>[] { SecurityContext.class }, (proxy, method, args) -> {
                        if (method.getName().equals("getUserPrincipal")) {
                            return new Identity(7L, "tester", Long.MAX_VALUE);
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });

            assertSame(failure, assertThrows(RuntimeException.class, () -> controller.importFile(part, security)));
            assertEquals(7L, failedUser[0]);
            assertTrue(closed.get());
        }
    }
}
