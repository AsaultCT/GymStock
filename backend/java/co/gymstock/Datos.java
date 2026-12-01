package co.gymstock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

class Datos {

    record Categoria(@NotBlank @Size(max = 100) String nombre) {}

    record Producto(
        @NotNull @Positive Long categoria_id,
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Size(max = 100) String marca,
        @NotBlank @Size(max = 1200) String descripcion,
        @NotBlank @Size(max = 120) String presentacion,
        @NotBlank @Size(max = 1200) String ficha,
        @NotBlank @Size(max = 1200) String precauciones,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal precio,
        @NotNull @PositiveOrZero Integer minimo,
        @NotNull @Pattern(regexp = "cacao|mono|sales|vegetal|[0-9]{8,20}") String imagen,
        @NotNull Boolean activo
    ) {}

    record Cliente(
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Email @Size(max = 180) String email,
        @NotBlank @Pattern(regexp = "[+0-9() -]{7,30}") String telefono,
        @NotBlank @Size(max = 240) String direccion
    ) {}

    record Promocion(
        @NotNull @Positive Long producto_id,
        @NotNull @Positive @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal porcentaje,
        @NotNull LocalDate inicio,
        @NotNull LocalDate fin,
        @NotNull Boolean activo
    ) {}

    record Movimiento(
        @NotNull @Positive Long producto_id,
        @NotNull @Pattern(regexp = "ENTRADA|AJUSTE") String tipo,
        @NotNull Integer cantidad,
        @NotBlank @Size(max = 200) String motivo
    ) {}

    record Linea(@NotNull @Positive Long producto_id, @Min(1) @Max(10000) int cantidad) {}

    record Compra(
        @Valid @NotNull Cliente cliente,
        @NotEmpty @Size(max = 100) List<@Valid @NotNull Linea> lineas
    ) {}

    record Estado(@NotBlank String estado) {}
}
