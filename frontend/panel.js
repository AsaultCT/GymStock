import { api, cop, parametros, texto } from "./api.js";
const campos = {
    categorias: ["nombre"],
    productos: [
        "nombre",
        "categoria_id",
        "marca",
        "descripcion",
        "presentacion",
        "ficha",
        "precauciones",
        "precio",
        "minimo",
        "imagen",
        "activo",
    ],
    clientes: ["nombre", "email", "telefono", "direccion"],
    promociones: ["producto_id", "porcentaje", "inicio", "fin", "activo"],
    movimientos: ["producto_id", "tipo", "cantidad", "motivo"],
};
const columnas = {
    productos: ["id", "nombre", "categoria_id", "precio", "stock", "activo"],
    categorias: ["id", "nombre"],
    clientes: campos.clientes,
    promociones: ["id", ...campos.promociones],
    pedidos: ["id", "fecha", "nombre", "estado", "total"],
};
const nombres = {
    dashboard: "Resumen",
    categorias: "Categorías",
    categoria_id: "Categoría",
    producto_id: "Producto",
    pedido_id: "Pedido",
    descripcion: "Descripción",
    presentacion: "Presentación",
    minimo: "Stock mínimo",
    email: "Correo",
    telefono: "Teléfono",
    direccion: "Dirección",
    imagen: "Fotografía",
    ficha: "Ficha técnica",
    ranking: "Más vendidos",
    bajos: "Stock bajo",
    pendientes: "Pedidos pendientes",
    cambio_neto: "Cambio neto",
    neto: "Precio final",
};
function titulo(k) {
    return nombres[k] || k.charAt(0).toUpperCase() + k.slice(1);
}
function elemento(tipo, valor) {
    const nodo = document.createElement(tipo);
    nodo.textContent = valor;
    return nodo;
}
function boton(padre, nombre, accion, clase = "quiet") {
    const b = elemento("button", nombre);
    b.type = "button";
    b.className = clase;
    b.onclick = accion;
    padre.append(b);
    return b;
}
function opciones(select, primera, registros) {
    select.replaceChildren(new Option(primera, ""));
    for (const r of registros)
        select.add(new Option(r.nombre + (r.presentacion ? " · " + r.presentacion : ""), r.id));
}
function exportar(tipo, cols, filas) {
    function celda(valor) {
        const cadena = String(valor ?? "").replace(/^[=+@\-\t\r]/, (m) => "'" + m);
        return '"' + cadena.replaceAll('"', '""') + '"';
    }
    const lineas = [cols.map(celda).join(";")];
    for (const fila of filas) {
        const valores = [];
        for (const columna of cols) {
            valores.push(celda(fila[columna]));
        }
        lineas.push(valores.join(";"));
    }
    const csv = lineas.join("\r\n");
    const enlace = document.createElement("a");
    enlace.href = URL.createObjectURL(
        new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8" }),
    );
    enlace.download = "gymstock-" + tipo + ".csv";
    enlace.click();
    setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
}
export async function administracion(panel) {
    const respuesta = await fetch("/panel.html");
    if (!respuesta.ok) {
        throw Error("No se pudo cargar el panel.");
    }
    panel.innerHTML = await respuesta.text();
    const buscar = (s) => panel.querySelector(s);
    const editor = buscar(".editor"),
        filtros = buscar(".filters"),
        detalle = buscar(".pedido");
    let seccion = "dashboard",
        tipo = "inventario",
        id = null,
        categorias = [],
        productos = [],
        filas = [],
        cols = [],
        ocupado = false;
    async function actuar(accion) {
        if (ocupado) {
            return;
        }
        ocupado = true;
        panel.inert = true;
        buscar(".error").hidden = true;
        buscar(".success").hidden = true;
        try {
            await accion();
        } catch (e) {
            texto(panel, ".error", e.message);
            buscar(".error").hidden = false;
        } finally {
            ocupado = false;
            panel.inert = false;
        }
    }
    function exito(mensaje) {
        texto(panel, ".success", mensaje);
        buscar(".success").hidden = false;
    }
    function sesion(usuario) {
        buscar("#acceso").hidden = !!usuario;
        buscar("#gestion").hidden = !usuario;
        texto(panel, "#salir", "Salir · " + usuario);
    }
    function mostrar(k, v) {
        if (v == null) {
            return "—";
        }
        if (k === "producto_id" || k === "categoria_id") {
            const lista = k === "producto_id" ? productos : categorias;
            const item = lista.find((r) => r.id === v);
            return item ? item.nombre + " (#" + v + ")" : v;
        }
        if (k === "fecha")
            return new Date(v).toLocaleString("es-CO", { timeZone: "America/Bogota" });
        if (["total", "precio", "valor", "ventas", "neto"].includes(k)) {
            return cop(v);
        }
        if (k === "activo") {
            return v ? "Sí" : "No";
        }
        return v;
    }
    function controles() {
        const informe = seccion === "informes",
            mov = seccion === "movimientos",
            ped = seccion === "pedidos";
        filtros.hidden = !(informe || mov || ped);
        const visibles = {
            tipo: informe,
            desde: ped || mov || (informe && tipo !== "inventario"),
            hasta: ped || mov || (informe && tipo !== "inventario"),
            cliente: ped,
            estado: ped,
            producto: mov || (informe && tipo !== "ventas"),
            categoria: informe && tipo === "inventario",
            bajo: informe && tipo === "inventario",
        };
        for (const [k, visible] of Object.entries(visibles)) {
            const campo = filtros.elements[k];
            campo.disabled = !visible;
            campo.parentElement.hidden = !visible;
        }
        buscar("#csv").hidden = !informe;
        buscar("#nuevo").hidden = !campos[seccion];
        texto(panel, "#nuevo", mov ? "Registrar movimiento +" : "Nuevo registro +");
        texto(panel, ".bar h2", titulo(seccion));
        for (const b of buscar(".tabs").children)
            b.classList.toggle("on", b.dataset.seccion === seccion);
    }
    function tabla() {
        buscar("thead").replaceChildren();
        buscar("tbody").replaceChildren();
        buscar(".tablewrap").hidden = seccion === "dashboard";
        buscar(".vacia").hidden = seccion === "dashboard" || !!filas.length;
        if (seccion === "dashboard") {
            return;
        }
        const cab = document.createElement("tr");
        for (const k of cols) cab.append(elemento("th", titulo(k)));
        const acciones = seccion === "pedidos" || (campos[seccion] && seccion !== "movimientos");
        if (acciones) cab.append(elemento("th", "Acciones"));
        buscar("thead").append(cab);
        for (const r of filas) {
            const tr = document.createElement("tr");
            for (const k of cols) tr.append(elemento("td", mostrar(k, r[k])));
            if (acciones) {
                const td = document.createElement("td");
                tr.append(td);
                if (seccion === "pedidos")
                    boton(td, "Detalle", () =>
                        actuar(async () => verPedido(await api("/admin/pedidos/" + r.id))),
                    );
                else {
                    boton(td, "Editar", () => editar(r), "link");
                    boton(
                        td,
                        "Eliminar",
                        () =>
                            actuar(async () => {
                                if (!confirm("¿Eliminar el registro #" + r.id + "?")) {
                                    return;
                                }
                                await api("/admin/" + seccion + "/" + r.id, "DELETE");
                                await cargar();
                                exito("Registro eliminado.");
                            }),
                        "link",
                    );
                }
            }
            buscar("tbody").append(tr);
        }
    }
    async function cargar() {
        controles();
        let totales = {};
        const query = parametros(filtros);
        query.delete("tipo");
        filas = [];
        cols = [];
        if (seccion === "dashboard") totales = await api("/admin/dashboard");
        else if (["movimientos", "informes"].includes(seccion)) {
            const r = await api(
                "/admin/informes/" + (seccion === "movimientos" ? seccion : tipo) + "?" + query,
            );
            totales = r.totales;
            filas = r.filas;
            cols = Object.keys(filas[0] || {});
        } else {
            filas = await api("/admin/" + seccion + "?" + query);
            cols = columnas[seccion];
        }
        buscar(".metrics").replaceChildren();
        for (const [k, v] of Object.entries(totales)) {
            const div = document.createElement("div");
            div.append(elemento("dt", titulo(k)), elemento("dd", mostrar(k, v)));
            buscar(".metrics").append(div);
        }
        tabla();
        buscar("#csv").disabled = !filas.length;
    }
    async function abrir(s) {
        seccion = s;
        editor.hidden = true;
        detalle.hidden = true;
        filtros.reset();
        filtros.elements.tipo.value = tipo;
        [categorias, productos] = await Promise.all([
            api("/admin/categorias"),
            api("/admin/productos"),
        ]);
        opciones(filtros.elements.producto, "Todos", productos);
        opciones(filtros.elements.categoria, "Todas", categorias);
        await cargar();
    }
    function editar(r = {}) {
        id = r.id;
        editor.hidden = false;
        texto(editor, "h3", id ? "Editar #" + id : "Nuevo registro");
        editor.querySelector("p").hidden = seccion !== "movimientos";
        const fields = editor.querySelector(".fields");
        fields.replaceChildren();
        for (const k of campos[seccion]) {
            const label = elemento("label", titulo(k));
            let input;
            if (["categoria_id", "producto_id", "imagen", "tipo"].includes(k)) {
                input = document.createElement("select");
                if (k === "categoria_id") opciones(input, "Selecciona una categoría", categorias);
                if (k === "producto_id") opciones(input, "Selecciona un producto", productos);
                if (k === "tipo")
                    for (const t of ["ENTRADA", "AJUSTE"]) input.add(new Option(t, t));
                if (k === "imagen") {
                    input.add(new Option("Sin fotografía", "cacao"));
                    for (const p of productos)
                        if (p.fuente)
                            input.add(new Option(p.nombre + " · " + p.presentacion, p.imagen));
                    if (r.imagen && !Array.from(input.options).some((o) => o.value === r.imagen))
                        input.add(new Option("Imagen actual", r.imagen));
                }
            } else {
                input = document.createElement("input");
                if (k === "activo") input.type = "checkbox";
                if (["inicio", "fin"].includes(k)) input.type = "date";
                if (k === "email") input.type = "email";
                if (["cantidad", "minimo", "precio", "porcentaje"].includes(k)) {
                    input.type = "number";
                    input.step = ["precio", "porcentaje"].includes(k) ? "0.01" : "1";
                }
            }
            input.name = k;
            input.required = k !== "activo";
            if (k === "activo") input.checked = r.activo ?? true;
            else input.value = r[k] ?? { minimo: 0, imagen: "cacao", tipo: "ENTRADA" }[k] ?? "";
            label.append(input);
            fields.append(label);
        }
    }
    editor.onsubmit = (e) => {
        e.preventDefault();
        actuar(async () => {
            const datos = Object.fromEntries(new FormData(editor));
            for (const c of editor.elements) {
                if (c.type === "number" || ["producto_id", "categoria_id"].includes(c.name))
                    datos[c.name] = Number(c.value);
                if (c.type === "checkbox") datos[c.name] = c.checked;
            }
            await api("/admin/" + seccion + (id ? "/" + id : ""), id ? "PUT" : "POST", datos);
            await abrir(seccion);
            exito("Cambios guardados.");
        });
    };
    function verPedido(p) {
        detalle.hidden = false;
        texto(detalle, "h3", `Pedido #${p.id} · ${p.estado}`);
        texto(detalle, ".contacto", [p.nombre, p.email, p.telefono].join(" · "));
        texto(detalle, ".direccion", p.direccion);
        const partidas = detalle.querySelector(".partidas");
        partidas.replaceChildren();
        for (const l of p.lineas)
            partidas.append(
                elemento(
                    "p",
                    `${l.cantidad} × ${l.nombre} · ${cop(l.neto)} / unidad · descuento ${l.descuento}%`,
                ),
            );
        texto(detalle, "strong", "Total: " + cop(p.total));
        const acciones = detalle.querySelector(".actions");
        acciones.replaceChildren();
        function estado(n, nombre) {
            boton(acciones, nombre, () =>
                actuar(async () => {
                    if (!confirm("¿Cambiar el pedido a " + n + "?")) {
                        return;
                    }
                    verPedido(
                        await api("/admin/pedidos/" + p.id + "/estado", "PUT", { estado: n }),
                    );
                    await cargar();
                    exito("Estado actualizado.");
                }),
            );
        }
        if (p.estado === "PENDIENTE") estado("CONFIRMADO", "Confirmar");
        if (p.estado === "CONFIRMADO") estado("ENTREGADO", "Marcar entregado");
        if (["PENDIENTE", "CONFIRMADO"].includes(p.estado)) estado("CANCELADO", "Cancelar pedido");
        boton(acciones, "Cerrar detalle", () => (detalle.hidden = true));
    }
    for (const s of ["dashboard", ...Object.keys(campos), "pedidos", "informes"])
        boton(buscar(".tabs"), titulo(s), () => actuar(() => abrir(s)), "").dataset.seccion = s;
    buscar(".login").onsubmit = (e) => {
        e.preventDefault();
        actuar(async () => {
            const form = buscar(".login");
            await api("/login", "POST", new URLSearchParams(new FormData(form)));
            form.reset();
            sesion((await api("/admin/sesion")).usuario);
            await abrir("dashboard");
        });
    };
    buscar("#salir").onclick = () =>
        actuar(async () => {
            await api("/logout", "POST");
            sesion(null);
        });
    buscar("#nuevo").onclick = () => editar();
    buscar(".cerrar").onclick = () => (editor.hidden = true);
    filtros.onsubmit = (e) => {
        e.preventDefault();
        actuar(cargar);
    };
    filtros.elements.tipo.onchange = () => {
        tipo = filtros.elements.tipo.value;
        filtros.reset();
        filtros.elements.tipo.value = tipo;
        actuar(cargar);
    };
    buscar("#csv").onclick = () => exportar(tipo, cols, filas);
    await actuar(async () => {
        try {
            sesion((await api("/admin/sesion")).usuario);
        } catch (e) {
            if (e.estado === 401) {
                return;
            }
            throw e;
        }
        await abrir("dashboard");
    });
}
