package co.gymstock;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import org.springframework.validation.FieldError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class Errores {

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> negocio(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("mensaje", e.getReason()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<?> referencia() {
        return ResponseEntity.status(409).body(
            Map.of(
                "mensaje",
                "Registro duplicado, valor fuera de rango o registro relacionado. Si tiene historial, desactive el producto."
            )
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> invalido(MethodArgumentNotValidException e) {
        List<String> campos = new ArrayList<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            if (!campos.contains(error.getField())) {
                campos.add(error.getField());
            }
        }
        return ResponseEntity.badRequest().body(Map.of("mensaje", "Revise los campos: " + campos));
    }
}
