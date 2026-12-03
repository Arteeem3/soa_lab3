package ru.itmo.soa.spacemarine.web.exception;

import ru.itmo.soa.spacemarine.api.dto.ErrorResponse;
import ru.itmo.soa.spacemarine.api.exception.NotFoundException;
import ru.itmo.soa.spacemarine.api.exception.ValidationException;

import javax.ejb.EJBException;
import javax.json.bind.JsonbException;
import javax.ws.rs.ProcessingException;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class.getName());
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private String now() {
        return LocalDateTime.now().format(DATE_FORMATTER);
    }

    private Response buildJson(int status, String message) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(ErrorResponse.of(status, message, now()))
                .build();
    }

    @Override
    public Response toResponse(Throwable ex) {
        Throwable current = ex;
        if (current instanceof EJBException) {
            EJBException ejbEx = (EJBException) current;
            if (ejbEx.getCausedByException() != null) {
                current = ejbEx.getCausedByException();
            } else if (ejbEx.getCause() != null) {
                current = ejbEx.getCause();
            }
        }

        if (current instanceof NotFoundException) {
            LOG.warning("Not found: " + current.getMessage());
            return buildJson(Response.Status.NOT_FOUND.getStatusCode(), current.getMessage());
        }

        if (current instanceof ValidationException) {
            ValidationException vex = (ValidationException) current;
            LOG.warning("Validation error (" + vex.getCode() + "): " + vex.getMessage());
            return buildJson(vex.getCode(), vex.getMessage());
        }

        if (current instanceof JsonbException || current instanceof ProcessingException) {
            String detail = current.getCause() != null ? current.getCause().getMessage() : current.getMessage();
            LOG.warning("Request parse error: " + detail);
            return buildJson(Response.Status.BAD_REQUEST.getStatusCode(), "Некорректное тело запроса: " + detail);
        }

        if (current instanceof WebApplicationException) {
            WebApplicationException wae = (WebApplicationException) current;
            int status = wae.getResponse() != null ? wae.getResponse().getStatus() : 500;
            String message;
            if (status == 404) {
                message = "Эндпоинт не найден";
            } else if (status == 405) {
                message = "HTTP-метод не поддерживается для данного ресурса";
            } else if (status == 400) {
                message = "Некорректный формат запроса";
            } else if (status == 415) {
                message = "Неподдерживаемый Content-Type (ожидается application/json)";
            } else {
                message = wae.getMessage() != null ? wae.getMessage() : "Ошибка обработки запроса";
            }
            LOG.warning("WebApplicationException (" + status + "): " + message);
            return buildJson(status, message);
        }

        LOG.log(Level.SEVERE, "Internal server error", current);
        return buildJson(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), "Внутренняя ошибка сервера");
    }
}
