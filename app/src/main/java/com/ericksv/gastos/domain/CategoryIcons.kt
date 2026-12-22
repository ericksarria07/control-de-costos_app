package com.ericksv.gastos.domain

/** Iconos de categoría. Si la persona no eligió uno, se adivina por el nombre de la categoría. */
object CategoryIcons {
    val all = listOf(
        "comida", "cafe", "transporte", "auto", "casa", "servicios", "telefono", "salud", "ocio", "viaje",
        "ropa", "educacion", "mascotas", "regalo", "suscripciones", "sueldo", "ingresos", "otros",
    )

    /** Palabras de cada icono, sin tildes; basta con que el nombre contenga una. El orden importa: gana la primera. */
    private val words = listOf(
        "cafe" to listOf("cafe"),
        "comida" to listOf("comida", "super", "mercado", "restaurante", "almuerzo", "desayuno", "cena", "pulperia", "aliment"),
        "auto" to listOf("auto", "carro", "gasolina", "combustible", "vehiculo", "moto"),
        "transporte" to listOf("transporte", "taxi", "bus", "uber", "pasaje"),
        "casa" to listOf("casa", "alquiler", "renta", "hogar"),
        "telefono" to listOf("telefono", "celular", "recarga"),
        "servicios" to listOf("servicio", "luz", "agua", "energia", "cable", "internet"),
        "salud" to listOf("salud", "medic", "farmacia", "doctor", "hospital", "clinica"),
        "suscripciones" to listOf("suscripcion", "netflix", "spotify", "streaming"),
        "ocio" to listOf("ocio", "entretenimiento", "cine", "salida", "diversion", "fiesta"),
        "viaje" to listOf("viaje", "vacacion", "hotel", "vuelo"),
        "ropa" to listOf("ropa", "zapato", "vestido"),
        "educacion" to listOf("educacion", "escuela", "colegio", "universidad", "curso", "libro"),
        "mascotas" to listOf("mascota", "perro", "gato", "veterinari"),
        "regalo" to listOf("regalo", "cumple", "donacion"),
        "sueldo" to listOf("sueldo", "salario", "quincena", "nomina"),
        "ingresos" to listOf("ingreso", "venta", "extra", "interes"),
    )

    /** El icono elegido si es válido; si no, el que corresponde al nombre. */
    fun of(name: String, chosen: String, isIncome: Boolean): String =
        chosen.takeIf { it in all } ?: guess(name, isIncome)

    fun guess(name: String, isIncome: Boolean): String {
        val text = Search.normalize(name)
        return words.firstOrNull { (_, list) -> list.any { it in text } }?.first ?: if (isIncome) "ingresos" else "otros"
    }
}
