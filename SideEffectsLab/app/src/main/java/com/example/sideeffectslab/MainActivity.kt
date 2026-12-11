package com.example.sideeffectslab

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "SideEffectsLab"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { SideEffectsApp() } }
    }
}

@Composable
fun SideEffectsApp() {
    var selected by remember { mutableIntStateOf(0) }
    val screens = listOf("Task 1 · Splash", "Task 2 · Snackbar", "Task 3 · Lifecycle", "Task 4 · SideEffect", "Task 5 · Scroll", "Task 6 · produceState")
    Scaffold(topBar = {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text("SideEffectsLab", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                screens.forEachIndexed { index, label ->
                    TextButton(onClick = { selected = index }) { Text(if (selected == index) "• ${index + 1}" else "${index + 1}") }
                }
            }
            Text(screens[selected], style = MaterialTheme.typography.titleMedium)
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            when (selected) {
                0 -> SplashTask()
                1 -> SnackbarTask()
                2 -> LifecycleTask()
                3 -> SideEffectTask()
                4 -> ScrollTask()
                else -> ProduceStateTask()
            }
        }
    }
}

// TASK 1: The first variant captures the original callback; the second reads the latest callback.
@Composable
fun SplashTask() {
    var version by remember { mutableIntStateOf(0) }
    val latestCallback by rememberUpdatedState(newValue = { Log.d(TAG, "updatedState -> onTimeout v$version") })

    LaunchedEffect(Unit) {
        while (true) { delay(500); version++ }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Parent callback version: v$version")
        Text("Both effects wait 2 seconds. Check Logcat (tag: $TAG).")
        LaunchedEffect(Unit) {
            val capturedVersion = version
            delay(2_000)
            Log.d(TAG, "captured -> onTimeout v$capturedVersion")
        }
        LaunchedEffect(Unit) {
            delay(2_000)
            latestCallback()
        }
        Button(onClick = { Log.d(TAG, "Current callback is v$version") }) { Text("Log current version") }
        Text("Expected: captured variant logs an old version; rememberUpdatedState logs the latest version.")
        Text("If onTimeout were the LaunchedEffect key, each new lambda would restart the 2-second delay.")
    }
}

// TASK 2: Callback-triggered suspend work belongs in rememberCoroutineScope.
@Composable
fun SnackbarTask() {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var alternateScreen by remember { mutableStateOf(false) }
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { inner ->
        Column(Modifier.fillMaxWidth().padding(inner).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!alternateScreen) {
                Text("Tap the button to launch showSnackbar from an onClick callback.")
                Button(onClick = { scope.launch { snackbarHostState.showSnackbar("Hello from rememberCoroutineScope!") } }) { Text("Show snackbar") }
                Button(onClick = { alternateScreen = true }) { Text("Navigate to another screen") }
            } else {
                Text("Another screen (simulated navigation). The previous screen's scope is cancelled when it leaves composition.")
                Button(onClick = { alternateScreen = false }) { Text("Back") }
            }
        }
    }
    // LaunchedEffect is a composable and cannot be invoked inside onClick. showSnackbar is suspend, so launch is needed.
}

// TASK 3: Register and always remove a lifecycle observer.
@Composable
fun LifecycleTask() {
    var visible by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Show logger")
            Switch(checked = visible, onCheckedChange = { visible = it })
        }
        if (visible) {
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_STOP) {
                        Log.d(TAG, "Lifecycle event: $event")
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                Log.d(TAG, "addObserver")
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    Log.d(TAG, "removeObserver")
                }
            }
            Text("Observer is registered. Toggle the switch five times and compare add/remove lines in Logcat.")
        } else Text("Logger composable is hidden; onDispose should have removed its observer.")
    }
}

object Analytics {
    var userType: String = "guest"
}

// TASK 4: SideEffect publishes committed Compose state to an external object.
@Composable
fun SideEffectTask() {
    var userType by remember { mutableStateOf("guest") }
    val runCount = remember { AtomicInteger(0) }
    SideEffect {
        Analytics.userType = userType
        val count = runCount.incrementAndGet()
        Log.d(TAG, "SideEffect #$count -> Analytics.userType=${Analytics.userType}")
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Selected user type: $userType")
        Text("External Analytics.userType: ${Analytics.userType}")
        Text("SideEffect executions: ${runCount.get()} (also printed in Logcat)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { userType = "guest" }) { Text("Guest") }
            Button(onClick = { userType = "member" }) { Text("Member") }
            Button(onClick = { userType = "admin" }) { Text("Admin") }
        }
        Text("SideEffect runs after a successful composition is applied. A direct body call could run during a composition attempt that is later discarded.")
    }
}

// TASK 5: Compare direct state reads with derivedStateOf and observe threshold crossings with snapshotFlow.
@Composable
fun ScrollTask() {
    var useDerived by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val derivedRecompositions = remember { AtomicInteger(0) }
    val directRecompositions = remember { AtomicInteger(0) }
    var eventCount by remember { mutableIntStateOf(0) }
    val showButton by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { index -> index > 0 }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                eventCount++
                Log.d(TAG, "Scrolled past first item event #$eventCount")
            }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = useDerived, onClick = { useDerived = true }, label = { Text("derivedStateOf") })
            FilterChip(selected = !useDerived, onClick = { useDerived = false }, label = { Text("Direct read") })
        }
        Text("Mode: ${if (useDerived) "derivedStateOf" else "direct read"}")
        if (useDerived) {
            SideEffect {
                val count = derivedRecompositions.incrementAndGet()
                Log.d(TAG, "derivedStateOf composition #$count")
            }
            if (showButton) Button(onClick = { scope.launch { listState.animateScrollToItem(0) } }) { Text("Scroll to top") }
            Text("Derived-mode compositions: ${derivedRecompositions.get()}")
        } else {
            val directShowButton = listState.firstVisibleItemIndex > 0
            SideEffect {
                val count = directRecompositions.incrementAndGet()
                Log.d(TAG, "direct-read composition #$count")
            }
            if (directShowButton) Button(onClick = { scope.launch { listState.animateScrollToItem(0) } }) { Text("Scroll to top") }
            Text("Direct-read compositions: ${directRecompositions.get()}")
        }
        Text("Threshold analytics events: $eventCount (one event per transition from index 0 to index > 0)")
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
            items((0..99).toList()) { number ->
                Text("List item $number", Modifier.fillMaxWidth().padding(12.dp))
                HorizontalDivider()
            }
        }
    }
}

sealed interface ImageLoadState {
    data object Loading : ImageLoadState
    data class Success(val message: String) : ImageLoadState
    data class Error(val message: String) : ImageLoadState
}

private suspend fun fakeLoad(url: String): ImageLoadState {
    delay(500)
    return if (url.endsWith(".png", ignoreCase = true)) ImageLoadState.Success("Loaded image from $url")
    else ImageLoadState.Error("Unsupported image URL: $url")
}

// TASK 6 BONUS: produceState converts a suspend producer into Compose State.
@Composable
fun ProduceStateTask() {
    var url by remember { mutableStateOf("https://example.com/photo.png") }
    val loadState by produceState<ImageLoadState>(initialValue = ImageLoadState.Loading, key1 = url) {
        Log.d(TAG, "produceState started for $url")
        value = ImageLoadState.Loading
        try {
            value = fakeLoad(url)
            // Reassigning the same value does not create a new observable state change.
            value = value
        } finally {
            Log.d(TAG, "produceState cancelled/finished for $url")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Image URL") }, modifier = Modifier.fillMaxWidth())
        Text("State:")
        when (val state = loadState) {
            ImageLoadState.Loading -> CircularProgressIndicator()
            is ImageLoadState.Success -> Text("SUCCESS: ${state.message}")
            is ImageLoadState.Error -> Text("ERROR: ${state.message}")
        }
        Text("Try a URL ending in .png, then try .jpg. Watch Logcat (tag: $TAG) when changing the URL or leaving this screen.")
    }
}
