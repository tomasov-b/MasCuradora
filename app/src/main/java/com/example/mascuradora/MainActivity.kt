package com.example.mascuradora

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import com.example.mascuradora.data.local.AppDatabase
import com.example.mascuradora.data.repository.ComparisonRepository
import com.example.mascuradora.ui.MainScreen
import com.example.mascuradora.ui.theme.MascuradoraTheme
import com.example.mascuradora.viewmodel.ComparisonViewModel
import com.example.mascuradora.viewmodel.ComparisonViewModelFactory

class MainActivity : ComponentActivity() {
    private val database by lazy {
        Room.databaseBuilder(applicationContext, AppDatabase::class.java, "drink-comparison.db").build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MascuradoraTheme {
                ComparisonApp(database)
            }
        }
    }
}

@Composable
private fun ComparisonApp(database: AppDatabase) {
    val context = LocalContext.current
    val preferences = context.getSharedPreferences("drink-comparison", Context.MODE_PRIVATE)
    val viewModel: ComparisonViewModel = viewModel(
        factory = ComparisonViewModelFactory(ComparisonRepository(database), preferences)
    )
    MainScreen(viewModel = viewModel, context = context)
}
