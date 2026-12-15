package com.cukupsampaigajian

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cukupsampaigajian.ui.route.AppRouter
import com.cukupsampaigajian.ui.theme.CukupSampaiGajianTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as CukupSampaiGajianApp).container
        setContent {
            CukupSampaiGajianTheme {
                AppRouter(container = container)
            }
        }
    }
}
