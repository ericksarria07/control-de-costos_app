package com.ericksv.gastos.data

import com.ericksv.gastos.domain.Exchange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.YearMonth

fun interface RateSource {
    /** Tasas de cada día del mes. Lanza IOException si no se pueden obtener. */
    suspend fun month(month: YearMonth): List<Rate>
}

/** Tasa oficial del Banco Central de Nicaragua. Lo único que se envía es el año y el mes. */
object BancoCentral : RateSource {
    private const val ADDRESS = "https://servicios.bcn.gob.ni/Tc_Servicio/ServicioTC.asmx"
    private const val TIMEOUT_MS = 8000

    override suspend fun month(month: YearMonth): List<Rate> = withContext(Dispatchers.IO) {
        val body = """<?xml version="1.0" encoding="utf-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body>
            <RecuperaTC_Mes xmlns="http://servicios.bcn.gob.ni/"><Ano>${month.year}</Ano><Mes>${month.monthValue}</Mes></RecuperaTC_Mes>
            </soap:Body></soap:Envelope>""".trimIndent()
        val connection = URL(ADDRESS).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "text/xml; charset=utf-8")
            connection.setRequestProperty("SOAPAction", "\"http://servicios.bcn.gob.ni/RecuperaTC_Mes\"")
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val rates = Exchange.parseMonth(connection.inputStream.bufferedReader().use { it.readText() }, month)
            if (rates.isEmpty()) throw IOException("Respuesta sin tasas")
            rates.map { (date, value) -> Rate(date, value) }
        } finally {
            connection.disconnect()
        }
    }
}
