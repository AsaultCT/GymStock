package co.gymstock;

import static co.gymstock.Datos.*;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Transactional
class CatalogoController {

    final Base b;

    CatalogoController(Base b) {
        this.b = b;
    }

    static final String CATALOGO = """
        SELECT x.*, ROUND(x.precio * (100 - x.descuento) / 100, 2) neto
        FROM (
            SELECT p.*, c.nombre categoria, COALESCE(v.unidades, 0) vendidas,
                COALESCE((
                    SELECT MAX(r.porcentaje)
                    FROM promocion r
                    WHERE r.producto_id = p.id AND r.activo = true
                        AND CURRENT_DATE BETWEEN r.inicio AND r.fin
                ), 0) descuento
            FROM producto p
            JOIN categoria c ON c.id = p.categoria_id
            LEFT JOIN (
                SELECT d.producto_id, SUM(d.cantidad) unidades
                FROM detalle d
                JOIN pedido o ON o.id = d.pedido_id
                WHERE o.estado = 'ENTREGADO'
                GROUP BY d.producto_id
            ) v ON v.producto_id = p.id
            WHERE p.activo = true
        ) x
        """;

    @GetMapping("/productos")
    List<Map<String, Object>> productos(
        @RequestParam(defaultValue = "") String q,
        @RequestParam(required = false) Long categoria,
        @RequestParam(required = false) BigDecimal min,
        @RequestParam(required = false) BigDecimal max,
        @RequestParam(defaultValue = "false") boolean disponible,
        @RequestParam(defaultValue = "false") boolean oferta,
        @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "") String marca,
        @RequestParam(defaultValue = "popularidad") String orden
    ) {
        var sql = new StringBuilder(
            "SELECT * FROM (" + CATALOGO + ") z WHERE (LOWER(nombre) LIKE ? OR LOWER(marca) LIKE ?)"
        );
        var args = new ArrayList<Object>();
        String like = "%" + q.strip().toLowerCase(Locale.ROOT) + "%";
        args.add(like);
        args.add(like);
        if (categoria != null) {
            sql.append(" AND categoria_id=?");
            args.add(categoria);
        }
        if (!marca.isBlank()) {
            sql.append(" AND marca=?");
            args.add(marca);
        }
        if (min != null) {
            sql.append(" AND neto>=?");
            args.add(min);
        }
        if (max != null) {
            sql.append(" AND neto<=?");
            args.add(max);
        }
        if (disponible) {
            sql.append(" AND stock>0");
        }
        if (oferta) {
            sql.append(" AND descuento>0");
        }
        String order = switch (orden) {
            case "menor" -> "neto ASC";
            case "mayor" -> "neto DESC";
            case "nombre" -> "nombre";
            default -> "vendidas DESC";
        };
        args.add(24L * Math.max(0, pagina));
        return b.rows(sql + " ORDER BY " + order + ",id LIMIT 24 OFFSET ?", args.toArray());
    }

    @GetMapping("/productos/ranking")
    List<Map<String, Object>> ranking() {
        return b.rows(CATALOGO + " WHERE vendidas>0 ORDER BY vendidas DESC,id LIMIT 5");
    }

    @GetMapping("/productos/marcas")
    Object marcas() {
        return b.db.queryForList(
            "SELECT DISTINCT marca FROM producto WHERE activo=true ORDER BY marca",
            String.class
        );
    }

    @GetMapping("/productos/{id}")
    Object producto(@PathVariable long id) {
        return b.one(CATALOGO + " WHERE x.id=?", id);
    }

    @GetMapping("/categorias")
    Object categorias() {
        return b.rows(
            "SELECT c.* FROM categoria c WHERE EXISTS(SELECT 1 FROM producto p WHERE p.categoria_id=c.id AND p.activo=true) ORDER BY nombre"
        );
    }

    @GetMapping("/promociones")
    Object ofertas() {
        return b.rows(
            "SELECT r.* FROM promocion r JOIN producto p ON p.id=r.producto_id WHERE p.activo=true AND r.activo=true AND CURRENT_DATE BETWEEN r.inicio AND r.fin"
        );
    }

    @GetMapping("/admin/{recurso:categorias|productos|clientes|promociones}")
    Object listar(@PathVariable String recurso) {
        return b.rows("SELECT * FROM " + tabla(recurso) + " ORDER BY id DESC");
    }

    String tabla(String r) {
        return switch (r) {
            case "categorias" -> "categoria";
            case "productos" -> "producto";
            case "clientes" -> "cliente";
            case "promociones" -> "promocion";
            default -> throw new IllegalArgumentException();
        };
    }

    @DeleteMapping("/admin/{recurso:categorias|productos|clientes|promociones}/{id}")
    Object eliminar(@PathVariable String recurso, @PathVariable long id) {
        var t = tabla(recurso);
        b.one("SELECT id FROM " + t + " WHERE id=? FOR UPDATE", id);
        b.db.update("DELETE FROM " + t + " WHERE id=?", id);
        return Map.of("id", id);
    }

    @PostMapping("/admin/categorias")
    Object nueva(@Valid @RequestBody Categoria v) {
        return categoria(null, v);
    }

    @PutMapping("/admin/categorias/{id}")
    Object categoria(@PathVariable Long id, @Valid @RequestBody Categoria v) {
        return Map.of("id", b.save("categoria", "nombre", id, v.nombre()));
    }

    @PostMapping("/admin/productos")
    Object nuevo(@Valid @RequestBody Producto v) {
        return producto(null, v);
    }

    @PutMapping("/admin/productos/{id}")
    Object producto(@PathVariable Long id, @Valid @RequestBody Producto v) {
        return Map.of(
            "id",
            b.save(
                "producto",
                "categoria_id,nombre,marca,descripcion,presentacion,ficha,precauciones,precio,minimo,imagen,activo",
                id,
                v.categoria_id(),
                v.nombre(),
                v.marca(),
                v.descripcion(),
                v.presentacion(),
                v.ficha(),
                v.precauciones(),
                v.precio(),
                v.minimo(),
                v.imagen(),
                v.activo()
            )
        );
    }

    @PostMapping("/admin/clientes")
    Object nuevo(@Valid @RequestBody Cliente v) {
        return cliente(null, v);
    }

    @PutMapping("/admin/clientes/{id}")
    Object cliente(@PathVariable Long id, @Valid @RequestBody Cliente v) {
        return Map.of("id", guardarCliente(b, id, v));
    }

    static long guardarCliente(Base b, Long id, Cliente v) {
        return b.save(
            "cliente",
            "nombre,email,telefono,direccion",
            id,
            v.nombre(),
            v.email(),
            v.telefono(),
            v.direccion()
        );
    }

    @PostMapping("/admin/promociones")
    Object nueva(@Valid @RequestBody Promocion v) {
        return promocion(null, v);
    }

    @PutMapping("/admin/promociones/{id}")
    Object promocion(@PathVariable Long id, @Valid @RequestBody Promocion v) {
        if (v.fin().isBefore(v.inicio())) throw Base.conflict("El fin debe ser posterior o igual al inicio");
        return Map.of(
            "id",
            b.save(
                "promocion",
                "producto_id,porcentaje,inicio,fin,activo",
                id,
                v.producto_id(),
                v.porcentaje(),
                v.inicio(),
                v.fin(),
                v.activo()
            )
        );
    }
}
