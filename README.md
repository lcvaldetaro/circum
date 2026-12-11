# Circum

[![Maven Central](https://img.shields.io/maven-central/v/club.gepetto/circum)](https://central.sonatype.com/artifact/club.gepetto/circum)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

Circum is a small Kotlin Multiplatform (KMP) library for the Model-View-Intent (MVI) pattern in Compose Multiplatform apps.

Circum supplies the **intent processor**: a `ViewModel` that receives intents from the UI, keeps a stack of states, and sends states and one-time effects back to the UI.
You write the processor one time, in `commonMain`. It runs on Android, iOS, Desktop and the Web.

## What Circum does

- The UI sends **intents** to the processor. The UI does not change the state directly.
- The processor handles each intent in one function, `onIntentCommand`, and sets a new **state**.
- Compose collects the state with `collectState` and shows it.
- Each state goes on a **state stack**. To go back to the previous screen state, call `popState()`. This is useful for "back" in wizards, editors and detail screens.
- For one-time events, such as a snackbar message or a navigation request, the processor sends an **effect**. Effects are not kept on the stack.
- `circumIntentProcessor<T>()` gets the processor in a composable, through Koin.

```text
 ┌──────────┐  sendIntentCommand(intent)  ┌──────────────────────┐
 │          │ ──────────────────────────► │                      │
 │ Compose  │                             │  CircumIntent-       │
 │   UI     │ ◄────────── collectState ── │  Processor           │
 │          │ ◄───────── collectEffect ── │  (onIntentCommand)   │
 └──────────┘                             └──────────────────────┘
                                             │ setState pushes
                                             ▼
                                          [ state stack ]
```

## A pure KMP library

- All the main API is in `commonMain`, in the package `club.gepetto.circum`. Your processors, states, intents and effects are common code.
- Circum uses only multiplatform libraries: Compose runtime, AndroidX Lifecycle `ViewModel`, kotlinx coroutines and Koin.
- Only small parts are platform code: the clock, how `circumIntentProcessor()` finds the processor, and an optional Android base activity.

## Targets

| Platform | KMP target | How `circumIntentProcessor()` finds the processor |
| :--- | :--- | :--- |
| Android (minimum SDK 24) | `androidTarget` | Koin. If Koin is not started, the `ViewModelProvider` of the activity. |
| Desktop JVM (tested on Windows and macOS) | `jvm("desktop")` | Koin |
| iOS device | `iosArm64` | Koin |
| iOS simulator (Apple silicon Mac) | `iosSimulatorArm64` | Koin |
| Web | `wasmJs` (browser) | Koin |

Notes:

- There is no `iosX64` target (iOS simulator on an Intel Mac) and no `js` target. Use `wasmJs` for the Web.
- The JVM parts are compiled for Java 21. A Desktop app that uses Circum needs Java 21 or newer.
- Circum is built with Kotlin 2.4.21 and Compose Multiplatform 1.12.2. Use the same versions, or newer ones, in your app.

## Installation

Circum is on Maven Central. Use the latest version from the badge above.

Circum declares its dependencies as `implementation`. Your code uses some of their types (`ViewModel`, `viewModelScope`, Koin modules), so add them to your app too.

```toml
# gradle/libs.versions.toml
[versions]
circum = "<version>"
koin = "4.2.2"
lifecycle = "2.11.0"
coroutines = "1.11.0"

[libraries]
circum = { module = "club.gepetto:circum", version.ref = "circum" }
koin-core = { module = "io.insert-koin:koin-core", version.ref = "koin" }
koin-compose = { module = "io.insert-koin:koin-compose", version.ref = "koin" }
androidx-lifecycle-viewmodel = { module = "androidx.lifecycle:lifecycle-viewmodel", version.ref = "lifecycle" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
```

```kotlin
// shared/build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.circum)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
```

The versions above are the versions that Circum is built with. Newer versions usually work.

## Quick start: a counter

### 1. State, intents and effects

```kotlin
import club.gepetto.circum.CircumEffect

data class CounterState(val count: Int = 0)

sealed interface CounterIntent {
    data object Increment : CounterIntent
    data object Decrement : CounterIntent
    data object Undo : CounterIntent
}

class CounterEffect(val message: String) : CircumEffect()
```

### 2. The intent processor

```kotlin
import club.gepetto.circum.CircumIntentProcessor

class CounterProcessor : CircumIntentProcessor<CounterState, CounterIntent, CounterEffect>() {

    override fun onIntentCommand(intent: CounterIntent, state: CounterState?) {
        val current = state ?: CounterState()   // state is null before the first setState
        when (intent) {
            CounterIntent.Increment -> setState(current.copy(count = current.count + 1))
            CounterIntent.Decrement -> {
                if (current.count == 0) {
                    sendEffect(CounterEffect("The counter cannot go below zero"))
                } else {
                    setState(current.copy(count = current.count - 1))
                }
            }
            CounterIntent.Undo -> popState()    // go back to the previous state on the stack
        }
    }
}
```

### 3. Register the processor with Koin

```kotlin
import org.koin.dsl.module

val appModule = module {
    single { CounterProcessor() }
}
```

Start Koin one time when the app starts. See [Platform setup](#platform-setup).

### 4. The screen

```kotlin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import club.gepetto.circum.circumIntentProcessor

@Composable
fun CounterScreen() {
    val processor = circumIntentProcessor<CounterProcessor>()
    val state by processor.collectState(CounterState())
    val effect by processor.collectEffect()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(effect) {
        effect?.let { snackbarHostState.showSnackbar(it.message) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(Modifier.padding(padding)) {
            Text("Count: ${state.count}")
            Row {
                Button(onClick = { processor.sendIntentCommand(CounterIntent.Decrement) }) { Text("-") }
                Button(onClick = { processor.sendIntentCommand(CounterIntent.Increment) }) { Text("+") }
                TextButton(onClick = { processor.sendIntentCommand(CounterIntent.Undo) }) { Text("Undo") }
            }
        }
    }
}
```

## A complete example: a notes screen

This example shows the usual parts of a real screen:

- Load data with a suspend function, and show a loading state.
- Show an error state with a "Retry" button.
- Open a detail state, and go back with the state stack.
- Send one-time effects for messages.
- Get the dependencies of the processor from Koin.

### Model

```kotlin
data class Note(val id: Long, val text: String)

interface NotesRepository {
    suspend fun loadNotes(): List<Note>
    suspend fun saveNote(note: Note)
    suspend fun deleteNote(id: Long)
}

sealed interface NotesState {
    data object Loading : NotesState
    data class Failed(val reason: String) : NotesState
    data class Browsing(val notes: List<Note>) : NotesState
    data class Editing(val note: Note, val notes: List<Note>) : NotesState
}

sealed interface NotesIntent {
    data object Load : NotesIntent
    data class Open(val note: Note) : NotesIntent
    data object New : NotesIntent
    data class Save(val text: String) : NotesIntent
    data class Delete(val note: Note) : NotesIntent
    data object Back : NotesIntent
}

sealed class NotesEffect : CircumEffect() {
    class Message(val text: String) : NotesEffect()
}
```

The effects are plain classes, not `data` classes. See [Rules and pitfalls](#rules-and-pitfalls).

### Processor

```kotlin
import androidx.lifecycle.viewModelScope
import club.gepetto.circum.CircumIntentProcessor
import kotlinx.coroutines.launch

class NotesProcessor(
    private val repository: NotesRepository,
) : CircumIntentProcessor<NotesState, NotesIntent, NotesEffect>() {

    override fun onIntentCommand(intent: NotesIntent, state: NotesState?) {
        when (intent) {
            NotesIntent.Load -> load()

            is NotesIntent.Open -> {
                val notes = (state as? NotesState.Browsing)?.notes ?: return
                setState(NotesState.Editing(intent.note, notes))       // pushed on top of Browsing
            }

            NotesIntent.New -> {
                val notes = (state as? NotesState.Browsing)?.notes ?: return
                setState(NotesState.Editing(Note(id = 0, text = ""), notes))
            }

            is NotesIntent.Save -> {
                val editing = state as? NotesState.Editing ?: return
                viewModelScope.launch {
                    repository.saveNote(editing.note.copy(text = intent.text))
                    sendEffect(NotesEffect.Message("Note saved"))
                    load()
                }
            }

            is NotesIntent.Delete -> viewModelScope.launch {
                repository.deleteNote(intent.note.id)
                sendEffect(NotesEffect.Message("Note deleted"))
                load()
            }

            NotesIntent.Back -> {
                if (state is NotesState.Editing) popState()             // back to Browsing
            }
        }
    }

    private fun load() {
        replaceState(NotesState.Loading)
        viewModelScope.launch {
            try {
                replaceState(NotesState.Browsing(repository.loadNotes()))
            } catch (e: Exception) {
                replaceState(NotesState.Failed(e.message ?: "Unknown error"))
            }
        }
    }

    /** Replaces the top state. Use it for states that "Back" must not return to. */
    private fun replaceState(newState: NotesState) {
        if (peekStateStack() is NotesState.Loading || peekStateStack() is NotesState.Failed) {
            popStateStack()
        }
        if (newState is NotesState.Browsing) clearStateStack()   // Browsing is the root state
        setState(newState)
    }
}
```

Notes about the processor:

- `onIntentCommand` is not a `suspend` function. For suspend calls, launch a coroutine in `viewModelScope`.
- The `state` argument is the top of the stack at the time the intent arrives. After a suspend call, the state can be different. Use `peekStateStack()` or `withState { }` to read the current state.
- `setState` always pushes. `replaceState` above removes the Loading and Failed states first, so "Back" does not return to them.

### Koin module

```kotlin
val notesModule = module {
    single<NotesRepository> { InMemoryNotesRepository() }
    single { NotesProcessor(get()) }
}
```

### Screen

Collect the state one time, at the top of the screen. Pass the state and a callback down to the child composables.

```kotlin
@Composable
fun NotesScreen(processor: NotesProcessor = circumIntentProcessor<NotesProcessor>()) {
    val state by processor.collectState(NotesState.Loading)
    val effect by processor.collectEffect()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { processor.sendIntentCommand(NotesIntent.Load) }

    LaunchedEffect(effect) {
        when (val e = effect) {
            is NotesEffect.Message -> snackbarHostState.showSnackbar(e.text)
            null -> Unit
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        NotesContent(
            state = state,
            onIntent = { processor.sendIntentCommand(it) },
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun NotesContent(
    state: NotesState,
    onIntent: (NotesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        NotesState.Loading -> CircularProgressIndicator(modifier)

        is NotesState.Failed -> Column(modifier) {
            Text("Cannot load the notes: ${state.reason}")
            Button(onClick = { onIntent(NotesIntent.Load) }) { Text("Retry") }
        }

        is NotesState.Browsing -> Column(modifier) {
            Button(onClick = { onIntent(NotesIntent.New) }) { Text("New note") }
            LazyColumn {
                items(state.notes, key = { it.id }) { note ->
                    ListItem(
                        headlineContent = { Text(note.text) },
                        trailingContent = {
                            TextButton(onClick = { onIntent(NotesIntent.Delete(note)) }) {
                                Text("Delete")
                            }
                        },
                        modifier = Modifier.clickable { onIntent(NotesIntent.Open(note)) },
                    )
                }
            }
        }

        is NotesState.Editing -> {
            var text by remember(state.note.id) { mutableStateOf(state.note.text) }
            Column(modifier) {
                TextField(value = text, onValueChange = { text = it })
                Row {
                    TextButton(onClick = { onIntent(NotesIntent.Back) }) { Text("Cancel") }
                    Button(onClick = { onIntent(NotesIntent.Save(text)) }) { Text("Save") }
                }
            }
        }
    }
}
```

`NotesContent` gets only a state and a callback. You can show it in a `@Preview` without a processor:

```kotlin
@Preview
@Composable
private fun NotesContentPreview() {
    NotesContent(
        state = NotesState.Browsing(listOf(Note(1, "Buy milk"), Note(2, "Call Ana"))),
        onIntent = {},
    )
}
```

The text of the editor is local UI state (`remember`). It is not sent as an intent on each key press. This keeps the state stack small. See [Rules and pitfalls](#rules-and-pitfalls).

### System "back" button

Send the `Back` intent from the back handler of your platform or navigation library. For example, on Android with `androidx.activity.compose.BackHandler`, in `NotesScreen`:

```kotlin
BackHandler(enabled = state is NotesState.Editing) {
    processor.sendIntentCommand(NotesIntent.Back)
}
```

## Platform setup

Start Koin one time, before the first screen, with all the modules that register processors.
Put the start function in `commonMain`, so each platform calls the same code:

```kotlin
// shared/src/commonMain/kotlin/com/example/KoinSetup.kt
package com.example

import org.koin.core.context.startKoin

private var koinStarted = false

fun setupKoin() {
    if (koinStarted) return          // startKoin fails if you call it two times
    koinStarted = true
    startKoin {
        modules(appModule, notesModule)
    }
}
```

### Android

Call `setupKoin()` in your `Application` class. Register the class in `AndroidManifest.xml` with `android:name=".MyApp"`.

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        setupKoin()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { NotesScreen() }
        }
    }
}
```

On Android, Koin is optional. If Koin is not started, `circumIntentProcessor()` gets the processor from the `ViewModelProvider` of the activity. Then the processor must have a constructor with no arguments, and its life is the life of the activity.

There are also Android functions that are not composables. Use them, for example, in an activity:

```kotlin
val processor = circumIntentProcessor<CounterProcessor>(context = this)
val sameProcessor = circumModel<CounterProcessor>(this)
```

Both use the `ViewModelProvider` of the activity.

`CircumBaseActivity` is an optional `AppCompatActivity`. It turns on edge-to-edge display, and its `isActivityRecreated` property is `true` after a configuration change.

### iOS

Call `setupKoin()` in the Kotlin function that makes the view controller:

```kotlin
// shared/src/iosMain/kotlin/com/example/MainViewController.kt
package com.example

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    setupKoin()
    return ComposeUIViewController {
        MaterialTheme { NotesScreen() }
    }
}
```

```swift
// iosApp/ContentView.swift
import SwiftUI
import Shared   // The name of your KMP framework

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView().ignoresSafeArea()
    }
}
```

### Desktop (JVM)

```kotlin
fun main() {
    setupKoin()
    application {
        Window(onCloseRequest = ::exitApplication, title = "Notes") {
            MaterialTheme { NotesScreen() }
        }
    }
}
```

Circum sends intents on `Dispatchers.Main`. On Desktop, `Dispatchers.Main` comes from `kotlinx-coroutines-swing`. A Compose Desktop app gets it from `compose.desktop.currentOs`. A JVM app without Compose Desktop must add it.

### Web (Wasm)

```kotlin
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    setupKoin()
    ComposeViewport(document.body!!) {
        MaterialTheme { NotesScreen() }
    }
}
```

## Testing a processor

A processor is common code, so you can test it in `commonTest`. Add `kotlinx-coroutines-test` and `kotlin-test` to `commonTest`.
Circum uses `Dispatchers.Main`. In tests, replace it with a test dispatcher:

```kotlin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class NotesProcessorTest {

    private class FakeRepository : NotesRepository {
        val notes = mutableListOf(Note(1, "Buy milk"))
        override suspend fun loadNotes() = notes.toList()
        override suspend fun saveNote(note: Note) { notes += note }
        override suspend fun deleteNote(id: Long) { notes.removeAll { it.id == id } }
    }

    @Test
    fun testOpenAndBackReturnsToList() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val processor = NotesProcessor(FakeRepository())

            processor.sendIntentCommand(NotesIntent.Load)
            val browsing = assertIs<NotesState.Browsing>(processor.peekStateStack())
            assertEquals(1, browsing.notes.size)

            processor.sendIntentCommand(NotesIntent.Open(browsing.notes.first()))
            assertIs<NotesState.Editing>(processor.peekStateStack())

            processor.sendIntentCommand(NotesIntent.Back)
            assertIs<NotesState.Browsing>(processor.peekStateStack())
        } finally {
            Dispatchers.resetMain()
        }
    }
}
```

## API summary

All functions below are members of `CircumIntentProcessor<STATE, INTENT, EFFECT>`, except where the table says otherwise.

### Intents

| Function | What it does |
| :--- | :--- |
| `onIntentCommand(intent, state)` | Override it. It receives each intent, and the top state of the stack (`null` if the stack is empty). |
| `sendIntentCommand(intent)` | Sends an intent. `onIntentCommand` runs on `Dispatchers.Main`. If it throws an exception, Circum prints the exception and continues. |
| `sendIntentCommand { last -> intent }` | Makes an intent from the last intent, and sends it. |
| `withIntentCommand { last -> }` | Runs code with the last intent. |

### State

| Function | What it does |
| :--- | :--- |
| `collectState(initialState)` | Composable. Returns a Compose `State`. Its first value is the top of the stack, or `initialState` if the stack is empty. |
| `setState(state)` | Pushes the state on the stack and sends it to the UI. |
| `setState { current -> newState }` | Makes a new state from the top state, then calls `setState`. |
| `withState { current -> }` | Runs code with the top state. |
| `popState()` | Removes the top state, and shows the previous state again. |
| `popState(newState)` | Removes the top two states, and shows `newState`. |
| `popStateTo(index, newState)` | Removes the states down to position `index` (`0` is the top), and shows the state at `index` again. If you give `newState`, it shows `newState` instead. |
| `popStateTo(state)` | Removes states until it finds `state`, and shows it again. If `state` is not on the stack, the stack becomes empty. |
| `peekStateStack(index = 0)` | Reads a state without changes. `0` is the top. |
| `pushStateStack(state)` / `popStateStack()` | Changes the stack only. The UI gets no new state. |
| `clearStateStack()`, `clearStateFromStack(state)`, `clearStatesFromStack(list)` | Remove states from the stack. The UI gets no new state. |
| `reissueState(state = null)` | Sends the state (or the top state) to the UI again. The stack does not change. |
| `replayStates()` | Sends all states, from the top to the bottom, and empties the stack. |
| `onStateUpdated { state -> }` | Receives states without Compose, for example in an Android `View`. |
| `reissueLastState(processors)` | Top-level function. Of all the processors in the list, it sends again the state of the processor that changed last. |

### Effects

| Function | What it does |
| :--- | :--- |
| `collectEffect()` | Composable. Returns a Compose `State` with the last effect, or `null`. |
| `sendEffect(effect)` | Sends an effect. It does not go on the stack. |
| `sendEffect { last -> effect }` | Makes an effect from the last effect, and sends it. |
| `withEffect { last -> }` | Runs code with the last effect. |
| `onEffectIssued { effect -> }` | Receives effects without Compose. |

### Getting a processor

| Function | Platform | What it does |
| :--- | :--- | :--- |
| `circumIntentProcessor<T>()` | All | Composable. Gets the processor from Koin (on Android, from the activity if Koin is not started). |
| `circumIntentProcessor<T>(context)` | Android | Not a composable. Gets the processor from the `ViewModelProvider` of the activity. |
| `circumModel<T>(context)` | Android | The same, with no initial intent or state. |

`CircumEffect` and `CircumState` are optional base classes. Your effects must extend `CircumEffect` only if you use `reissueLastState`.

## Rules and pitfalls

1. **Collect the state one time for each processor.** States and effects go through a channel. If two composables call `collectState` on the same processor, each state goes to only one of them. Collect at the top of the screen, and pass the state down. Do not use `collectState` and `onStateUpdated` together on one processor. The same rule applies to `collectEffect` and `onEffectIssued`.

2. **Register processors with `single` in Koin.** Then all screens get the same processor and the same state stack.

3. **`setState` always pushes.** The stack grows with each call. Do not set a new state on each key press or each animation frame. Keep that state in the UI with `remember`, or remove the old top state with `popStateStack()` before `setState`.

4. **Make effects plain classes, not `data` classes.** `collectEffect` gives a Compose `State`. If you send an effect that is equal to the last one, Compose sees no change and `LaunchedEffect(effect)` does not run again. Instances of a plain class are never equal, so each effect runs.

5. **Effects are conflated.** If you send two effects very quickly, the UI can get only the last one.

6. **Send the first intent from `LaunchedEffect`.** `circumIntentProcessor()` has `initialState` and `initialCommand` parameters. They run each time the composable recomposes. To load data one time, use `LaunchedEffect(Unit) { processor.sendIntentCommand(...) }`, or send the intent in the `init` block of the processor.

7. **Keep states immutable.** Use `data class` and `copy()`. If you change a state object, the old states on the stack change too, and `popState()` cannot restore them.

## Build from source

You need JDK 21. To build the iOS targets, you need a Mac with Xcode.

```bash
./gradlew :circum:assemble
./gradlew publishToMavenLocal
```

`publishToMavenLocal` puts the library in `~/.m2/repository`. To use it, add `mavenLocal()` to the repositories of your app.

## Issues

Report problems and requests on [GitHub Issues](https://github.com/lcvaldetaro/circum/issues).

## License

Copyright 2024-2026 Luiz Claudio Valdetaro.

This library is licensed under the [Apache License, Version 2.0](LICENSE).
