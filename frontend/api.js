
const moneda = new Intl.NumberFormat("es-CO", {

    style: "currency",
    currency: "COP",
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,

});


export function cop(valor) {
    return moneda.format(valor);
}


export async function api(ruta, metodo = "GET", datos) {

    const opciones = { method: metodo, headers: {}, cache: "no-store" };

    if (metodo !== "GET") {

        const csrf = await api("/csrf");
        opciones.headers[csrf.header] = csrf.token;

        if (datos instanceof URLSearchParams) opciones.body = datos;

        else if (datos !== undefined) {

            opciones.headers["Content-Type"] = "application/json";
            opciones.body = JSON.stringify(datos);
        }
    }

    const respuesta = await fetch("/api" + ruta, opciones);


    if (!respuesta.ok) {


        const detalle = await respuesta.json().catch(() => ({}));
        const error = new Error(

            detalle.mensaje ||
                {
                    401: "Acceso denegado. Inicie sesión.",
                    403: "Sesión expirada. Recargue e intente de nuevo.",
                    404: "El registro ya no está disponible.",
                }[respuesta.status] ||
                "No fue posible completar la operación.",
        );



        error.estado = respuesta.status;
        throw error;
    }


    if (respuesta.status !== 204) {
        return respuesta.json();
    }
}



export function parametros(formulario) {

    const filtros = new URLSearchParams();

    for (const [campo, valor] of new FormData(formulario)) {

        if (valor !== "") {
            
            filtros.set(campo, valor);
        }
    }
    return filtros;
}



export function texto(contenedor, selector, valor) {
    contenedor.querySelector(selector).textContent = valor;
}


export function plantilla(id) {
    return document.getElementById(id).content.cloneNode(true);
}
