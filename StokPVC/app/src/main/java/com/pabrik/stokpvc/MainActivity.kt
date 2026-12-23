package com.pabrik.stokpvc

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF155E75), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF1FA), onPrimaryContainer = Color(0xFF082F3A),
    secondaryContainer = Color(0xFFFFE0B2), onSecondaryContainer = Color(0xFF3E2600)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF67D4EE), onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF0E4F61), onPrimaryContainer = Color(0xFFCFF1FA),
    secondaryContainer = Color(0xFF6B4A12), onSecondaryContainer = Color(0xFFFFE0B2)
)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LaunchedEffect(vm.dark) {
                val bar = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { vm.dark }
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            MaterialTheme(colorScheme = if (vm.dark) Dark else Light) { App(vm) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(vm: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val menus = listOf(
        "Stok Gudang" to Icons.Filled.Inventory2,
        "Stok Masuk" to Icons.Filled.AddBox,
        "Barang Keluar" to Icons.Filled.LocalShipping,
        "Riwayat" to Icons.Filled.History
    )

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stok PVC Board") },
                actions = {
                    IconButton(onClick = vm::toggleTheme) {
                        Icon(if (vm.dark) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Ganti tema")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                menus.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(name) })
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            holder.SaveableStateProvider(tab) {
                when (tab) {
                    0 -> StockScreen(vm)
                    1 -> InScreen(vm)
                    2 -> OutScreen(vm)
                    else -> HistoryScreen(vm)
                }
            }
        }
    }
}
