package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AidatDatabase
import com.example.data.AidatRepository
import com.example.ui.AidatTakipApp
import com.example.ui.AidatViewModel
import com.example.ui.theme.AidatTakipTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val database = AidatDatabase.getInstance(applicationContext)
        val repository = AidatRepository(database.aidatDao())
        val factory = AidatViewModel.Factory(repository)

        setContent {
            AidatTakipTheme {
                val vm: AidatViewModel = viewModel(factory = factory)
                AidatTakipApp(viewModel = vm)
            }
        }
    }
}
