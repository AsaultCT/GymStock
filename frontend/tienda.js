import { api, cop, parametros, plantilla, texto } from "./api.js";
import { administracion } from "./panel.js";
const vista = document.querySelector("#vista");
const aviso = document.querySelector(".notice");
const error = document.querySelector("#error");


let cesta = {},
    recibo = null,
    filtros = new URLSearchParams();
try {
    for (const [id, n] of Object.entries(
        JSON.parse(localStorage.getItem("gymstock-cesta") || "{}"),
    ))
        if (/^\d+$/.test(id) && Number.isSafeInteger(n) && n > 0) cesta[id] = n;
} catch {
    cesta = {};
}


function contador() {
    let total = 0;
    for (const cantidad of Object.values(cesta)) {
        total += cantidad;
    }
    texto(document, "#unidades", total);
}


function guardar() {
    localStorage.setItem("gymstock-cesta", JSON.stringify(cesta));
    contador();
}


function fallo(e) {
    error.textContent = e.message;
    error.hidden = false;
}


function foto(bloque, p) {
    const caja = bloque.querySelector(".envase");
    if (!/^\d{8,20}$/.test(p.imagen)) {
        caja.textContent = "Sin fotografía";
        return;
    }
    const img = new Image();
    img.alt = p.nombre;
    img.src = "/productos/" + p.imagen + ".jpg";
    caja.append(img);
}



function precios(bloque, p) {
    texto(bloque, "strong", cop(p.neto));
    const anterior = bloque.querySelector("del");
    anterior.hidden = !p.descuento;
    anterior.textContent = cop(p.precio);
}


function disponibilidad(p) {
    if (p.stock === 0) {
        return "Agotado";
    }
    return p.stock <= p.minimo ? "Pocas unidades" : "Disponible";
}



function agregar(bloque, p) {
    const boton = bloque.querySelector("button");
    boton.disabled = !p.stock;
    boton.onclick = () => {
        let mensaje = "Alcanzó el stock disponible.";
        if ((cesta[p.id] || 0) < p.stock) {
            cesta[p.id] = (cesta[p.id] || 0) + 1;
            guardar();
            mensaje = p.nombre + " en el carrito.";
        }
        texto(aviso, "span", mensaje);
        aviso.hidden = false;
    };
}



async function inicio(bloque) {


    const ranking = await api("/productos/ranking");
    const destacado = ranking[0] || (await api("/productos"))[0];
    const portada = bloque.querySelector(".feature");
    if (destacado) {
        foto(portada, destacado);
        portada.href = "#producto/" + destacado.id;
        texto(portada, "small", destacado.marca);
        texto(portada, "strong", destacado.nombre);
        texto(portada, "div > span", destacado.presentacion);
    } else portada.hidden = true;
    const lista = bloque.querySelector(".ranking");
    for (const [i, p] of ranking.entries()) {
        const fila = plantilla("puesto");
        fila.querySelector("a").href = "#producto/" + p.id;
        texto(fila, "b", i + 1);
        foto(fila, p);
        texto(fila, "small", p.marca);
        texto(fila, "h3", p.nombre);
        texto(fila, "p", p.presentacion);
        precios(fila, p);
        texto(fila, ".rebaja", p.descuento ? "−" + p.descuento + "%" : "");
        texto(fila, "a > span", p.vendidas + " unidades vendidas");
        lista.append(fila);
    }
    if (!ranking.length) lista.textContent = "Aún no hay pedidos entregados.";
}





function tarjeta(p) {
    const bloque = plantilla("tarjeta");
    for (const a of bloque.querySelectorAll("a")) a.href = "#producto/" + p.id;
    foto(bloque, p);
    texto(bloque, ".byline", p.marca);
    texto(bloque, "h3 a", p.nombre);
    texto(bloque, "p", p.presentacion);
    precios(bloque, p);
    texto(bloque, "b", "−" + p.descuento + "%");
    bloque.querySelector("b").hidden = !p.descuento;
    texto(bloque, "small", disponibilidad(p));
    agregar(bloque, p);
    return bloque;
}




async function catalogo(bloque) {
    const form = bloque.querySelector("form"),
        grid = bloque.querySelector(".grid"),
        mas = bloque.querySelector("#mas");
    const [categorias, marcas] = await Promise.all([api("/categorias"), api("/productos/marcas")]);
    for (const c of categorias) form.elements.categoria.add(new Option(c.nombre, c.id));
    for (const m of marcas) form.elements.marca.add(new Option(m, m));
    for (const [k, v] of filtros) {
        const campo = form.elements[k];
        if (campo.type === "checkbox") campo.checked = v === "true";
        else campo.value = v;
    }
    let pagina = 0,
        revision = 0;
    async function buscar(siguiente = false) {
        const turno = ++revision;
        const paginaNueva = siguiente ? pagina + 1 : 0;
        filtros = parametros(form);
        const consulta = new URLSearchParams(filtros);
        consulta.set("pagina", paginaNueva);
        mas.hidden = true;
        try {
            const datos = await api("/productos?" + consulta);
            if (turno !== revision) {
                return;
            }
            if (!siguiente) grid.replaceChildren();
            for (const p of datos) grid.append(tarjeta(p));
            if (!grid.childElementCount)
                grid.textContent = "No encontramos productos con estos filtros.";
            pagina = paginaNueva;
            if (datos.length === 24) {
                consulta.set("pagina", pagina + 1);
                const otros = await api("/productos?" + consulta);
                if (turno === revision) mas.hidden = !otros.length;
            }
        } catch (e) {
            if (bloque.isConnected) fallo(e);
        }
    }
    form.onsubmit = (e) => {
        e.preventDefault();
        buscar();
    };
    form.elements.min.oninput = () => {
        form.elements.max.min = form.elements.min.value || 0;
    };
    for (const k of ["oferta", "disponible", "orden"])
        form.elements[k].onchange = () => form.requestSubmit();
    form.querySelector(".quiet").onclick = () => {
        form.reset();
        form.elements.max.min = 0;
        buscar();
    };
    mas.onclick = () => buscar(true);
    await buscar();
}





async function detalle(bloque, id) {
    const p = await api("/productos/" + Number(id));
    foto(bloque, p);
    texto(bloque, ".kicker", p.marca + " · " + p.categoria);
    texto(bloque, "h1", p.nombre);
    for (const k of ["presentacion", "descripcion", "ficha", "precauciones"])
        texto(bloque, "." + k, p[k]);
    precios(bloque, p);
    texto(bloque, ".rebaja", p.descuento ? "−" + p.descuento + "%" : "");
    texto(bloque, ".disponibilidad", disponibilidad(p));
    agregar(bloque, p);
    const enlace = bloque.querySelector(".fabricante");
    if (/^https?:\/\//i.test(p.fuente)) enlace.href = p.fuente;
    else enlace.hidden = true;
}




async function carrito(bloque) {
    const productos = [];
    for (const id of Object.keys(cesta)) {
        try {
            productos.push(await api("/productos/" + id));
        } catch (e) {
            if (e.estado !== 404) {
                throw e;
            }
            productos.push({
                id,
                nombre: "Producto retirado",
                neto: 0,
                stock: 0,
                presentacion: "",
            });
        }
    }
    const form = bloque.querySelector("form");
    function dibujar() {
        const lineas = bloque.querySelector("#lineas");
        lineas.replaceChildren();
        let total = 0,
            invalido = false;
        for (const p of productos) {
            const n = cesta[p.id];
            if (!n) continue;
            const fila = plantilla("linea");
            texto(fila, "h3", p.nombre);
            texto(fila, ".presentacion", p.presentacion);
            texto(fila, ".precio", cop(p.neto) + " por unidad");
            texto(fila, "span", n);
            if (n > p.stock) {
                texto(fila, "small", "Disponibles: " + p.stock + ". Ajusta la cantidad.");
                invalido = true;
            }
            total += p.neto * n;
            const menos = fila.querySelector(".menos"),
                mas = fila.querySelector(".mas");
            menos.disabled = n <= 1;
            mas.disabled = n >= p.stock;
            menos.onclick = () => cambiar(p, n - 1);
            mas.onclick = () => cambiar(p, n + 1);
            fila.querySelector(".quitar").onclick = () => cambiar(p, 0);
            lineas.append(fila);
        }
        const vacio = !lineas.childElementCount;
        bloque.querySelector("#vacio").hidden = !vacio;
        bloque.querySelector(".checkout").hidden = vacio;
        texto(bloque, "#total", "Total " + cop(total));
        form.querySelector("button").disabled = vacio || invalido;
    }
    function cambiar(p, n) {
        if (n) cesta[p.id] = n;
        else delete cesta[p.id];
        guardar();
        dibujar();
    }
    dibujar();
    form.onsubmit = async (e) => {
        e.preventDefault();
        const boton = form.querySelector("button");
        if (boton.disabled) {
            return;
        }
        boton.disabled = true;
        try {
            const lineas = [];
            for (const [id, cantidad] of Object.entries(cesta)) {
                lineas.push({ producto_id: Number(id), cantidad: cantidad });
            }
            recibo = await api("/pedidos", "POST", {
                cliente: Object.fromEntries(new FormData(form)),
                lineas,
            });
            cesta = {};
            guardar();
            location.hash = "recibo";
        } catch (e) {
            fallo(e);
            boton.disabled = false;
        }
    };
}




function comprobante(bloque) {
    texto(bloque, "p", "Recibimos tu pedido, " + recibo.nombre + ".");
    texto(bloque, "h1", "Pedido #" + recibo.id);
    for (const l of recibo.lineas) {
        const p = document.createElement("p");
        p.textContent = l.cantidad + " × " + l.nombre + " — " + cop(l.neto * l.cantidad);
        bloque.querySelector(".receipt div").append(p);
    }
    texto(bloque, "h3", "Total: " + cop(recibo.total));
}




async function navegar() {
    const [ruta, id] = location.hash.slice(1).split("/");
    let nombre = ruta || "inicio";
    if (nombre === "ofertas") {
        filtros.set("oferta", "true");
        nombre = "catalogo";
        history.replaceState(null, "", "#catalogo");
    }
    if (nombre === "recibo" && !recibo) nombre = "inicio";
    aviso.hidden = true;
    error.hidden = true;
    const bloque = document.createElement("div");
    vista.replaceChildren(bloque);
    for (const a of document.querySelectorAll(".nav nav a"))
        a.classList.toggle("actual", a.hash === "#" + nombre);
    window.scrollTo(0, 0);
    try {
        if (nombre === "admin") {
            await administracion(bloque);
            return;
        }
        if (!["producto", "catalogo", "carrito", "recibo"].includes(nombre)) nombre = "inicio";
        bloque.append(plantilla(nombre));
        switch (nombre) {
            case "inicio":
                await inicio(bloque);
                break;
            case "producto":
                await detalle(bloque, id);
                break;
            case "catalogo":
                await catalogo(bloque);
                break;
            case "carrito":
                await carrito(bloque);
                break;
            case "recibo":
                comprobante(bloque);
        }
    } catch (e) {
        if (bloque.isConnected) fallo(e);
    }
}



aviso.querySelector("button").onclick = () => (aviso.hidden = true);
document.querySelector("#saltar").onclick = (e) => {
    e.preventDefault();
    document.querySelector("main").focus();
};
contador();
window.addEventListener("hashchange", navegar);
navegar();
