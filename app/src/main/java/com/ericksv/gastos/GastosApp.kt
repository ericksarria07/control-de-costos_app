package com.ericksv.gastos

import android.app.Application
import com.ericksv.gastos.data.BancoCentral
import com.ericksv.gastos.data.GastosDatabase
import com.ericksv.gastos.data.Repository

class GastosApp : Application() {
    val repository by lazy { Repository(GastosDatabase.open(this), BancoCentral) }
}
