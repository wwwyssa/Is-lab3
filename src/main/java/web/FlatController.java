package web;

import dto.FlatData;
import dto.FlatRequest;
import jakarta.ejb.EJB;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import java.io.IOException;
import java.io.InputStream;
import service.auth.JwtService;
import service.exception.BadRequestException;
import service.flat.FlatImportFacade;
import service.flat.FlatSearch;
import service.flat.FlatService;
import service.flat.ImportHistoryService;

@Path("/flats")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class FlatController {
    @EJB
    private FlatService flatService;
    @EJB
    private FlatImportFacade flatImportFacade;
    @EJB
    private ImportHistoryService importHistoryService;

    @GET
    public Response list(@BeanParam PageParameters page, @QueryParam("name") String name,
                         @QueryParam("houseName") String houseName,
                         @QueryParam("numberOfRooms") String numberOfRooms,
                         @QueryParam("timeToMetroOnFoot") String timeToMetroOnFoot) {
        return ApiResponses.ok(flatService.list(new FlatSearch(page.toRequest(), name, houseName,
                QueryNumbers.optionalInt(numberOfRooms, "numberOfRooms"),
                QueryNumbers.optionalFloat(timeToMetroOnFoot, "timeToMetroOnFoot"))));
    }

    @POST
    public Response create(FlatRequest request, @Context UriInfo uriInfo, @Context SecurityContext securityContext) {
        FlatData flat = flatService.create(request, (JwtService.Identity) securityContext.getUserPrincipal());
        return ApiResponses.created(flat,
                uriInfo.getAbsolutePathBuilder().path(flat.id.toString()).build());
    }

    @POST
    @Path("/import")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response importFile(@FormParam("file") EntityPart part,
                               @Context SecurityContext securityContext)
            throws IOException {
        if (part == null) {
            throw new BadRequestException("Передайте XML-файл в поле file");
        }
        JwtService.Identity identity = (JwtService.Identity) securityContext.getUserPrincipal();
        try (InputStream file = part.getContent()) {
            try {
                return ApiResponses.ok(flatImportFacade.importFile(file, identity));
            } catch (RuntimeException exception) {
                importHistoryService.recordFailure(identity.userId());
                throw exception;
            }
        }
    }

    @GET
    @Path("/imports")
    public Response importHistory(@Context SecurityContext securityContext) {
        JwtService.Identity identity = (JwtService.Identity) securityContext.getUserPrincipal();
        return ApiResponses.ok(importHistoryService.list(identity.userId()));
    }

    @GET
    @Path("/{id}")
    public Response find(@PathParam("id") int id) {
        return ApiResponses.ok(flatService.find(id));
    }

    @PUT
    @Path("/{id}")
    public Response update(@PathParam("id") int id, FlatRequest request, @Context SecurityContext securityContext) {
        return ApiResponses.ok(flatService.update(id, request, (JwtService.Identity) securityContext.getUserPrincipal()));
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") int id, @Context SecurityContext securityContext) {
        return ApiResponses.ok(flatService.delete(id, (JwtService.Identity) securityContext.getUserPrincipal()));
    }
}
