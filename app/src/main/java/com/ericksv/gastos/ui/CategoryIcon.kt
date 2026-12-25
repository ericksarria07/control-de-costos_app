package com.ericksv.gastos.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.R

@DrawableRes
fun iconRes(key: String): Int = when (key) {
    "comida" -> R.drawable.ic_cat_comida
    "cafe" -> R.drawable.ic_cat_cafe
    "transporte" -> R.drawable.ic_cat_transporte
    "auto" -> R.drawable.ic_cat_auto
    "casa" -> R.drawable.ic_cat_casa
    "servicios" -> R.drawable.ic_cat_servicios
    "telefono" -> R.drawable.ic_cat_telefono
    "salud" -> R.drawable.ic_cat_salud
    "ocio" -> R.drawable.ic_cat_ocio
    "viaje" -> R.drawable.ic_cat_viaje
    "ropa" -> R.drawable.ic_cat_ropa
    "educacion" -> R.drawable.ic_cat_educacion
    "mascotas" -> R.drawable.ic_cat_mascotas
    "regalo" -> R.drawable.ic_cat_regalo
    "suscripciones" -> R.drawable.ic_cat_suscripciones
    "sueldo" -> R.drawable.ic_cat_sueldo
    "ingresos" -> R.drawable.ic_cat_ingresos
    "cambio" -> R.drawable.ic_exchange
    else -> R.drawable.ic_cat_otros
}

/** Icono de una categoría. Es decorativo: el nombre siempre va al lado. */
@Composable
fun CategoryIcon(key: String, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = appColors.yours) =
    Icon(painterResource(iconRes(key)), null, modifier.size(size), tint = tint)
