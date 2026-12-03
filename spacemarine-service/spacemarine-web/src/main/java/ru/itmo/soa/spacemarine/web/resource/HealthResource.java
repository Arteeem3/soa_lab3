package ru.itmo.soa.spacemarine.web.resource;

import ru.itmo.soa.spacemarine.web.service.SpaceMarineService;

import javax.enterprise.context.RequestScoped;
import javax.inject.Inject;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

@RequestScoped
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
public class HealthResource {

    @Inject
    private SpaceMarineService service;

    @GET
    public Response health() {
        boolean ejbUp = service.isEjbAvailable();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", ejbUp ? "UP" : "DOWN");
        body.put("service", "spacemarine-service");
        body.put("ejbBound", ejbUp);
        return Response.status(ejbUp ? Response.Status.OK : Response.Status.SERVICE_UNAVAILABLE)
                .entity(body)
                .build();
    }
}
