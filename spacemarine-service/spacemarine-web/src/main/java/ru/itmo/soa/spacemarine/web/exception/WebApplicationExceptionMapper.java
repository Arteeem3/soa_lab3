package ru.itmo.soa.spacemarine.web.exception;

import ru.itmo.soa.spacemarine.api.dto.ErrorResponse;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Logger;

@Provider
public class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {

    private static final Logger LOG = Logger.getLogger(WebApplicationExceptionMapper.class.getName());
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    @Override
    public Response toResponse(WebApplicationException ex) {
        int status = ex.getResponse() != null ? ex.getResponse().getStatus() : 500;
        String message;
        if (status == 404) {
            message = "Эндпоинт не найден";
        } else if (status == 405) {
            message = "HTTP-метод не поддерживается для данного ресурса";
        } else if (status == 400) {
            String detail = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            message = detail != null ? "Некорректный формат запроса: " + detail : "Некорректный формат запроса";
        } else if (status == 415) {
            message = "Неподдерживаемый Content-Type (ожидается application/json)";
        } else {
            message = ex.getMessage() != null ? ex.getMessage() : "Ошибка обработки запроса";
        }

        LOG.warning("HTTP " + status + ": " + message);
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(ErrorResponse.of(status, message, LocalDateTime.now().format(DATE_FORMATTER)))
                .build();
    }
}
