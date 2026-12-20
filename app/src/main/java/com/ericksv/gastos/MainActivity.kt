package com.ericksv.gastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ericksv.gastos.ui.AppViewModel
import com.ericksv.gastos.ui.GastosRoot
import com.ericksv.gastos.ui.GastosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { AppViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { GastosTheme { GastosRoot(viewModel) } }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppOpened()
    }
}
