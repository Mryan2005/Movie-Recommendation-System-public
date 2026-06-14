package top.movie.recommendation.portalmodule.exception;

import org.springframework.http.HttpStatus;

public final class PortalExceptions {

    private PortalExceptions() {
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(40000, HttpStatus.BAD_REQUEST, message);
    }

    public static BusinessException unauthorized(String message) {
        return new BusinessException(40100, HttpStatus.UNAUTHORIZED, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(40900, HttpStatus.CONFLICT, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(40400, HttpStatus.NOT_FOUND, message);
    }
}
