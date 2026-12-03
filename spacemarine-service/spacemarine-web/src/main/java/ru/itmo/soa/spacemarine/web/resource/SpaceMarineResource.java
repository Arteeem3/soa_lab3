package ru.itmo.soa.spacemarine.web.resource;

import ru.itmo.soa.spacemarine.api.dto.SpaceMarineDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarineInputDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarinesResponse;
import ru.itmo.soa.spacemarine.api.exception.ValidationException;
import ru.itmo.soa.spacemarine.web.service.SpaceMarineService;

import javax.enterprise.context.RequestScoped;
import javax.inject.Inject;
import javax.ws.rs.*;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.MultivaluedMap;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.UriInfo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequestScoped
@Path("/space-marines")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SpaceMarineResource {

    @Inject
    private SpaceMarineService service;

    @GET
    @Path("/health/average")
    public Response getAverageHealth() {
        Double average = service.getAverageHealth();
        return Response.ok(average).build();
    }

    @GET
    @Path("/search/by-name")
    public Response searchByName(@QueryParam("substring") String substring) {
        List<SpaceMarineDto> results = service.searchByName(substring);
        return Response.ok(results).build();
    }

    @GET
    @Path("/health/greater-than")
    public Response getByHealthGreaterThan(@QueryParam("threshold") String thresholdRaw) {
        if (thresholdRaw == null || thresholdRaw.trim().isEmpty()) {
            throw new ValidationException(400, "Отсутствует обязательный параметр: threshold");
        }
        Double threshold;
        try {
            threshold = Double.parseDouble(thresholdRaw.trim());
        } catch (NumberFormatException ex) {
            throw new ValidationException(400, "Некорректное значение параметра 'threshold': " + thresholdRaw);
        }
        List<SpaceMarineDto> results = service.getByHealthGreaterThan(threshold);
        return Response.ok(results).build();
    }

    @GET
    public Response getAll(@Context UriInfo uriInfo) {
        MultivaluedMap<String, String> queryParams = uriInfo.getQueryParameters();
        String sortBy = queryParams.getFirst("sortBy");
        String sortOrder = queryParams.getFirst("sortOrder");
        if (sortOrder == null) {
            sortOrder = "asc";
        }

        Integer page = parseOptionalInt("page", queryParams.getFirst("page"), 0);
        Integer pageSize = parseOptionalInt("pageSize", queryParams.getFirst("pageSize"), 10);

        Map<String, String> filters = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : queryParams.entrySet()) {
            String key = entry.getKey();
            if ("sortBy".equals(key) || "sortOrder".equals(key) || "page".equals(key) || "pageSize".equals(key)) {
                continue;
            }
            if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                filters.put(key, entry.getValue().get(0));
            }
        }

        SpaceMarinesResponse response = service.getAll(filters, sortBy, sortOrder, page, pageSize);
        return Response.ok(response).build();
    }

    @POST
    public Response create(SpaceMarineInputDto inputDto) {
        SpaceMarineDto created = service.create(inputDto);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/{id}")
    public Response getById(@PathParam("id") String idRaw) {
        Integer id = parsePathId(idRaw);
        return Response.ok(service.getById(id)).build();
    }

    @PUT
    @Path("/{id}")
    public Response update(@PathParam("id") String idRaw, SpaceMarineInputDto inputDto) {
        Integer id = parsePathId(idRaw);
        return Response.ok(service.update(id, inputDto)).build();
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String idRaw) {
        Integer id = parsePathId(idRaw);
        service.delete(id);
        return Response.noContent().build();
    }

    private Integer parsePathId(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new ValidationException(400, "Некорректное значение параметра 'id': " + raw);
        }
    }

    private Integer parseOptionalInt(String paramName, String raw, int defaultValue) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new ValidationException(400, "Некорректное значение параметра '" + paramName + "': " + raw);
        }
    }
}
