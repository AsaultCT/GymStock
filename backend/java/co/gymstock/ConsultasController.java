package co.gymstock;

import static co.gymstock.Datos.*;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;



@RestController
@RequestMapping("/api")
class ConsultasController {

    final Base b;
    final Operaciones ops;

    ConsultasController(Base b, Operaciones ops) {

        this.b = b;
        this.ops = ops;
    }


    //para recibir solicitudes post xd
    @PostMapping("/pedidos")
    Object comprar(@Valid @RequestBody Compra v) {
        return ops.comprar(v);
    }


    //lo mismo pero para solicitudes get
    @GetMapping("/admin/pedidos/{id}")
    Object detalle(@PathVariable long id) {
        return ops.detalle(id);
    }

    @PutMapping("/admin/pedidos/{id}/estado")
    Object estado(@PathVariable long id, @Valid @RequestBody Estado v) {
        return ops.estado(id, v.estado());
    }

    @PostMapping("/admin/movimientos")
    Object mover(@Valid @RequestBody Movimiento v) {
        ops.mover(v);
        return Map.of("registrado", true);
    }

    @GetMapping("/admin/dashboard")
    Object dashboard() {
        return b.one(
            "SELECT (SELECT COUNT(*) FROM pedido WHERE estado='PENDIENTE') pendientes,(SELECT COALESCE(SUM(total),0) FROM pedido WHERE estado='ENTREGADO') ventas,(SELECT COUNT(*) FROM producto WHERE activo=true AND stock<=minimo) bajos"
        );
    }



    static class Filtro {

        String sql = " WHERE 1=1";
        List<Object> args = new ArrayList<>();

        void add(String expr, Object v) {

            if (v != null && !v.equals("")) {

                sql += " AND " + expr;
                args.add(v);
            }
        }

        void fechas(String col, LocalDate desde, LocalDate hasta) {

            if (desde != null && hasta != null && hasta.isBefore(desde)) throw Base.conflict(
                "Rango de fechas invertido"
            );
            add(col + ">=?", desde);
            add(col + "<?", hasta == null ? null : hasta.plusDays(1));
        }
    }



    @GetMapping("/admin/pedidos")


    Object pedidos(

        @RequestParam(required = false) String estado,
        @RequestParam(defaultValue = "") String cliente,
        @RequestParam(required = false) LocalDate desde,
        @RequestParam(required = false) LocalDate hasta



    ) {

        var f = new Filtro();
        f.fechas("fecha", desde, hasta);
        f.add("estado=?", estado);


        if (!cliente.isBlank()) {

            String like = "%" + cliente.toLowerCase(Locale.ROOT) + "%";

            f.add("(LOWER(nombre) LIKE ? OR LOWER(email) LIKE ?)", like);

            f.args.add(like);
        }


        return b.rows("SELECT * FROM pedido" + f.sql + " ORDER BY id DESC", f.args.toArray());
    }




    @GetMapping("/admin/informes/{tipo:inventario|movimientos|ventas|ranking}")
    
    Object informe(
        @PathVariable String tipo,
        @RequestParam(required = false) LocalDate desde,
        @RequestParam(required = false) LocalDate hasta,
        @RequestParam(required = false) Long producto,
        @RequestParam(required = false) Long categoria,
        @RequestParam(defaultValue = "false") boolean bajo
    ) {
        var f = new Filtro();
        String query, totales, orden;
        switch (tipo) {
            case "inventario" -> {
                f.add("p.categoria_id=?", categoria);
                f.add("p.id=?", producto);
                if (bajo) {
                    f.sql += " AND p.stock<=p.minimo";
                }
                query =
                    "SELECT p.nombre,c.nombre categoria,p.stock,p.minimo,p.precio,p.stock*p.precio valor FROM producto p JOIN categoria c ON c.id=p.categoria_id" +
                    f.sql;
                totales = "COUNT(*) referencias,COALESCE(SUM(stock),0) unidades,COALESCE(SUM(valor),0) valor";
                orden = " ORDER BY nombre";
            }
            case "movimientos" -> {
                f.fechas("m.fecha", desde, hasta);
                f.add("m.producto_id=?", producto);
                query =
                    "SELECT m.id,m.fecha,p.nombre,m.tipo,m.cantidad,m.motivo,m.pedido_id FROM movimiento m JOIN producto p ON p.id=m.producto_id" +
                    f.sql;
                totales = "COUNT(*) registros,COALESCE(SUM(cantidad),0) cambio_neto";
                orden = " ORDER BY id DESC";
            }
            case "ventas" -> {
                f.fechas("fecha", desde, hasta);
                query = "SELECT id,fecha,nombre,total FROM pedido" + f.sql + " AND estado='ENTREGADO'";
                totales = "COUNT(*) pedidos,COALESCE(SUM(total),0) ventas";
                orden = " ORDER BY id DESC";
            }
            default -> {
                f.fechas("p.fecha", desde, hasta);
                f.add("d.producto_id=?", producto);
                query =
                    "SELECT d.producto_id,pr.nombre,SUM(d.cantidad) unidades,SUM(d.cantidad*d.neto) ventas FROM detalle d JOIN pedido p ON p.id=d.pedido_id JOIN producto pr ON pr.id=d.producto_id" +
                    f.sql +
                    " AND p.estado='ENTREGADO' GROUP BY d.producto_id,pr.nombre";
                totales = "COALESCE(SUM(unidades),0) unidades,COALESCE(SUM(ventas),0) ventas";
                orden = " ORDER BY unidades DESC,producto_id";
            }
        }
        return Map.of(
            "filas",
            b.rows(query + orden, f.args.toArray()),
            "totales",
            b.one("SELECT " + totales + " FROM (" + query + ") informe", f.args.toArray())
        );
    }
}
