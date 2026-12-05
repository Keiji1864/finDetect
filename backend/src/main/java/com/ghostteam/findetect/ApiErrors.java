package com.ghostteam.findetect;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    record Field(String field,String message) {}
    record ErrorBody(String code,String message,List<Field> details) {}

    @ExceptionHandler(PasswordError.class)
    public ResponseEntity<ErrorBody> password(PasswordError error) {
        var response=ResponseEntity.status(error.status).header("Cache-Control","no-store");
        if (error.retry>0) response.header("Retry-After",Integer.toString(error.retry));
        return response.body(new ErrorBody(error.code,"Не удалось выполнить запрос",List.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> invalid(MethodArgumentNotValidException error) {
        var fields=error.getBindingResult().getFieldErrors().stream()
                .map(e -> new Field(e.getField(),"Недопустимое значение")).toList();
        return ResponseEntity.badRequest().body(new ErrorBody("VALIDATION","Проверьте поля",fields));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorBody> rejected(ResponseStatusException error) {
        String code=switch(error.getStatusCode().value()) {
            case 401 -> "UNAUTHORIZED";
            case 409 -> "CONFLICT";
            case 413 -> "PAYLOAD_TOO_LARGE";
            default -> "INVALID_REQUEST";
        };
        return ResponseEntity.status(error.getStatusCode()).body(new ErrorBody(code,code,List.of()));
    }
}
