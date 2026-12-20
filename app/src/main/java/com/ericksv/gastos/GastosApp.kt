package com.ericksv.gastos

import android.app.Application
import android.content.Context
import com.ericksv.gastos.data.GastosDatabase
import com.ericksv.gastos.data.Repository

class GastosApp : Application() {
    val repository by lazy {
        Repository(GastosDatabase.open(this), getSharedPreferences("ajustes", Context.MODE_PRIVATE))
    }
}
