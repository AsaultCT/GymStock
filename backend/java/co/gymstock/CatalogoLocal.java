package co.gymstock;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
class CatalogoLocal implements ApplicationRunner {

    record Ref(
        String nombre,
        String marca,
        String categoria,
        String presentacion,
        int precio,
        String descripcion,
        String ficha,
        String precauciones,
        String imagen,
        String fuente,
        String foto
    ) {}

    final Base b;
    final ObjectMapper json;

    CatalogoLocal(Base b, ObjectMapper json) {
        this.b = b;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (
            (
                (Number) b.one("SELECT edicion FROM inicializacion_local FOR UPDATE").get("edicion")
            ).intValue() != 0
        ) return;
        var fecha = LocalDate.now(ZoneId.of("America/Bogota"));
        var rng = new Random(91417);
        Ref[] refs;
        try (var in = getClass().getResourceAsStream("/catalogo-local.json")) {
            refs = json.readValue(in, Ref[].class);
        }
        long[] ids = new long[refs.length];
        int[] saldo = new int[refs.length];
        for (int i = 0; i < refs.length; i++) {
            var p = refs[i];
            var cats = b.rows("SELECT id FROM categoria WHERE nombre=?", p.categoria);
            long cat = cats.isEmpty()
                ? b.insert("INSERT INTO categoria(nombre) VALUES(?)", p.categoria)
                : ((Number) cats.getFirst().get("id")).longValue();
            ids[i] = b.save(
                "producto",
                "categoria_id,nombre,marca,descripcion,presentacion,ficha,precauciones,precio,minimo,imagen,activo,fuente",
                null,
                cat,
                p.nombre,
                p.marca,
                p.descripcion,
                p.presentacion,
                p.ficha,
                p.precauciones,
                p.precio,
                4,
                p.imagen,
                true,
                p.fuente
            );
        }
        b.db.update(
            "UPDATE producto SET activo=false WHERE (id=1 AND nombre='Whey Cacao' AND marca='Serie Base') OR (id=2 AND nombre='Creatina Mono' AND marca='Serie Base') OR (id=3 AND nombre='Sales Cítricas' AND marca='Cota Norte') OR (id=4 AND nombre='Vegetal Vainilla' AND marca='Cota Norte')"
        );
        int[] percent = { 10, 15, 8, 12, 20, 10, 15, 5 };
        int[] start = { -20, -15, -10, -5, 7, 12, -65, -45 },
            end = { 15, 22, 10, 30, 20, 26, -40, -25 };
        for (int i = 0; i < 8; i++) b.save(
            "promocion",
            "producto_id,porcentaje,inicio,fin,activo",
            null,
            ids[i],
            percent[i],
            fecha.plusDays(start[i]),
            fecha.plusDays(end[i]),
            true
        );
        var names =
            "Paula Ríos,Simón Vélez,Mariana Gil,David Arango,Valeria Rueda,Samuel Ospina,Juliana Roa,Juan Cano,Lucía Giraldo,Andrés Duque,Catalina Prado,Daniel Mora,Sara Restrepo,Felipe Alba,Manuela Cano,Tomás Mejía,Laura Serna,Esteban Rojas,Isabel Ariza,Martín Ortiz,Daniela Pardo,Diego Peña,Luisa Acosta,Nicolás Pino,Ana Castro,Mateo Hoyos,Andrea Nieto,Camilo Solano,Elena Díaz,Santiago Parra".split(
                ","
            );
        long[] clients = new long[names.length];
        for (int i = 0; i < names.length; i++) {
            String email =
                java.text.Normalizer.normalize(
                    names[i].toLowerCase(Locale.ROOT),
                    java.text.Normalizer.Form.NFD
                )
                    .replaceAll("\\p{M}", "")
                    .replace(' ', '.') + "@example.test";
            clients[i] = b.save(
                "cliente",
                "nombre,email,telefono,direccion",
                null,
                names[i],
                email,
                "000" + (1000000 + rng.nextInt(8999999)),
                "Calle " +
                    (8 + rng.nextInt(90)) +
                    " # " +
                    (10 + rng.nextInt(65)) +
                    "-" +
                    (10 + rng.nextInt(89))
            );
        }
        for (int o = 0; o < 66; o++) {
            int day = -((int) ((65 - o) * 1.34));
            var time = fecha
                .plusDays(day)
                .atTime(day == 0 ? 0 : 8 + rng.nextInt(12), day == 0 ? 0 : rng.nextInt(60));
            String estado =
                o % 15 == 7 ? "CANCELADO" : o >= 63 ? "PENDIENTE" : o >= 59 ? "CONFIRMADO" : "ENTREGADO";
            long client = clients[o < 30 ? o : rng.nextInt(30)];
            long order = b.insert(
                "INSERT INTO pedido(cliente_id,fecha,estado,total,nombre,email,telefono,direccion) SELECT id,?,?,0,nombre,email,telefono,direccion FROM cliente WHERE id=?",
                time,
                estado,
                client
            );
            Set<Integer> lineas = new LinkedHashSet<>();
            lineas.add(rng.nextBoolean() ? rng.nextInt(4) : rng.nextInt(ids.length));
            if (rng.nextInt(4) != 0) lineas.add(rng.nextInt(ids.length));
            int total = 0;
            for (int i : lineas) {
                int qty = rng.nextInt(5) == 0 ? 2 : 1;
                int pct = i < 8 && day >= start[i] && day <= end[i] ? percent[i] : 0;
                int neto = (refs[i].precio * (100 - pct)) / 100;
                total += qty * neto;
                b.save(
                    "detalle",
                    "pedido_id,producto_id,nombre,cantidad,precio,descuento,neto",
                    null,
                    order,
                    ids[i],
                    refs[i].nombre,
                    qty,
                    refs[i].precio,
                    pct,
                    neto
                );
                movimiento(ids[i], order, "RESERVA", -qty, "Reserva de pedido", time);
                saldo[i] += qty;
                if (estado.equals("CANCELADO")) {
                    movimiento(ids[i], order, "DEVOLUCION", qty, "Cancelación de pedido", time.plusHours(1));
                    saldo[i] -= qty;
                }
            }
            b.db.update("UPDATE pedido SET total=? WHERE id=?", total, order);
        }
        for (int i = 0; i < ids.length; i++) {
            int restante = i == 12 || i == 19 ? 0 : i % 7 == 5 ? 2 : 10 + rng.nextInt(35);
            movimiento(
                ids[i],
                null,
                "ENTRADA",
                saldo[i] + restante,
                "Recepción de mercancía",
                fecha.minusDays(90).atStartOfDay()
            );
            b.db.update("UPDATE producto SET stock=? WHERE id=?", restante, ids[i]);
        }
        b.db.update("UPDATE inicializacion_local SET edicion=1");
    }

    private void movimiento(long p, Long o, String tipo, int n, String motivo, LocalDateTime fecha) {
        b.save(
            "movimiento",
            "producto_id,pedido_id,tipo,cantidad,motivo,fecha",
            null,
            p,
            o,
            tipo,
            n,
            motivo,
            fecha
        );
    }
}
