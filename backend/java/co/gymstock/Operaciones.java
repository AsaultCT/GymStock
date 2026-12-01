package co.gymstock;

import static co.gymstock.Datos.*;

import java.math.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Operaciones {

    final Base b;

    Operaciones(Base b) {
        this.b = b;
    }

    Map<String, Object> detalle(long id) {
        var p = b.one("SELECT * FROM pedido WHERE id=?", id);
        p.put("lineas", b.rows("SELECT * FROM detalle WHERE pedido_id=? ORDER BY producto_id", id));
        return p;
    }


    

    Map<String, Object> comprar(Compra v) {
        var cantidades = new TreeMap<Long, Integer>();
        for (var l : v.lineas())
            if (cantidades.put(l.producto_id(), l.cantidad()) != null) throw Base.conflict(
                "Producto repetido en el pedido"
            );
        var c = v.cliente();
        long cliente = CatalogoController.guardarCliente(b, null, c);
        long id = b.insert(
            "INSERT INTO pedido(cliente_id,fecha,estado,total,nombre,email,telefono,direccion) VALUES (?,CURRENT_TIMESTAMP,'PENDIENTE',0,?,?,?,?)",
            cliente,
            c.nombre(),
            c.email(),
            c.telefono(),
            c.direccion()
        );
        BigDecimal total = BigDecimal.ZERO;
        for (var e : cantidades.entrySet()) {
            var pid = e.getKey();
            var n = e.getValue();
            var p = b.one("SELECT * FROM producto WHERE id=? AND activo=true FOR UPDATE", pid);
            var precio = (BigDecimal) p.get("precio");
            var descuento = b.db.queryForObject(
                "SELECT COALESCE(MAX(porcentaje),0) FROM promocion WHERE producto_id=? AND activo=true AND CURRENT_DATE BETWEEN inicio AND fin",
                BigDecimal.class,
                pid
            );
            var neto = precio
                .multiply(BigDecimal.valueOf(100).subtract(descuento))
                .movePointLeft(2)
                .setScale(2, RoundingMode.HALF_UP);
            total = total.add(neto.multiply(BigDecimal.valueOf(n)));
            registrar(pid, id, "RESERVA", -n, "Reserva de pedido");
            b.insert(
                "INSERT INTO detalle(pedido_id,producto_id,nombre,cantidad,precio,descuento,neto) VALUES(?,?,?,?,?,?,?)",
                id,
                pid,
                p.get("nombre"),
                n,
                precio,
                descuento,
                neto
            );
        }
        b.db.update("UPDATE pedido SET total=? WHERE id=?", total, id);
        return detalle(id);
    }

    void registrar(long pid, Long pedido, String tipo, int n, String motivo) {
        int updated = b.db.update(
            "UPDATE producto SET stock=stock+? WHERE id=? AND CAST(stock AS DECIMAL(14,0))+? BETWEEN 0 AND 2147483647",
            n,
            pid,
            n
        );
        if (updated != 1) throw Base.conflict(
            "Stock insuficiente o cantidad fuera de rango para el producto #" + pid
        );
        b.insert(
            "INSERT INTO movimiento(producto_id,pedido_id,tipo,cantidad,motivo,fecha) VALUES(?,?,?,?,?,CURRENT_TIMESTAMP)",
            pid,
            pedido,
            tipo,
            n,
            motivo
        );
    }

    void mover(Movimiento v) {
        if (v.cantidad() == 0 || (v.tipo().equals("ENTRADA") && v.cantidad() < 0)) throw Base.conflict(
            "Una entrada debe ser positiva y un ajuste no puede ser cero"
        );
        registrar(v.producto_id(), null, v.tipo(), v.cantidad(), v.motivo());
    }

    Map<String, Object> estado(long id, String nuevo) {
        String actual = (String) b.one("SELECT estado FROM pedido WHERE id=? FOR UPDATE", id).get("estado");
        boolean valido = switch (actual) {
            case "PENDIENTE" -> Set.of("CONFIRMADO", "CANCELADO").contains(nuevo);
            case "CONFIRMADO" -> Set.of("ENTREGADO", "CANCELADO").contains(nuevo);
            default -> false;
        };
        if (!valido) throw Base.conflict("Transición no permitida desde " + actual + " a " + nuevo);
        if (nuevo.equals("CANCELADO")) {
            for (var row : b.rows(
                "SELECT producto_id,cantidad FROM detalle WHERE pedido_id=? ORDER BY producto_id",
                id
            ))
                registrar(
                    ((Number) row.get("producto_id")).longValue(),
                    id,
                    "DEVOLUCION",
                    ((Number) row.get("cantidad")).intValue(),
                    "Cancelación de pedido"
                );
        }
        b.db.update("UPDATE pedido SET estado=? WHERE id=?", nuevo, id);
        return detalle(id);
    }
}
