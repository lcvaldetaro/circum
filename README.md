# Circum

[![Maven Central](https://img.shields.io/maven-central/v/club.gepetto/circum)](https://central.sonatype.com/artifact/club.gepetto/circum)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

Circum is a Kotlin Multiplatform library for the Model-View-Intent (MVI) pattern in Compose Multiplatform apps.
It supplies the intent processor: the part that receives intents, keeps a stack of states, and sends states and effects to the UI.

## Platforms

| Platform | Target |
| :--- | :--- |
| Android | `androidTarget` (minimum SDK 24) |
| Desktop (JVM; tested on Windows and macOS) | `jvm("desktop")` |
| iOS | `iosArm64`, `iosSimulatorArm64` |
| Web | `wasmJs` |

## Concepts

- **Intent:** a command from the UI, for example "the user clicked Save".
- **State:** what the UI shows. Each new state goes on a state stack, so you can go back to a previous state.
- **Effect:** a one-time event, for example a message or a navigation request. Effects are not kept on the stack.
- **`CircumIntentProcessor<STATE, INTENT, EFFECT>`:** a `ViewModel` that receives intents in `onIntentCommand` and sends states and effects.

## Installation

The library is on Maven Central. Use the latest version from the badge above.

Gradle (Kotlin DSL), in a Kotlin Multiplatform module:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("club.gepetto:circum:<version>")
        }
    }
}
```

## Usage

1. Make the state, intent and effect types, and an intent processor:

```kotlin
data class CounterState(val count: Int = 0)

sealed class CounterIntent {
    data object Increment : CounterIntent()
    data object Reset : CounterIntent()
}

class CounterEffect(val message: String) : CircumEffect()

class CounterProcessor : CircumIntentProcessor<CounterState, CounterIntent, CounterEffect>() {
    override fun onIntentCommand(intent: CounterIntent, state: CounterState?) {
        val current = state ?: CounterState()
        when (intent) {
            CounterIntent.Increment -> setState(current.copy(count = current.count + 1))
            CounterIntent.Reset -> {
                setState(CounterState())
                sendEffect(CounterEffect("Counter reset"))
            }
        }
    }
}
```

2. Register the processor with Koin:

```kotlin
startKoin {
    modules(module { single { CounterProcessor() } })
}
```

On Android, if Koin is not started, `circumIntentProcessor()` gets the processor from the `ViewModelProvider` of the activity.

3. Use the processor in a composable:

```kotlin
@Composable
fun CounterScreen() {
    val processor = circumIntentProcessor<CounterProcessor>()
    val state by processor.collectState(CounterState())

    Button(onClick = { processor.sendIntentCommand(CounterIntent.Increment) }) {
        Text("Count: ${state.count}")
    }
}
```

To go back to the previous state, call `popState()`. To receive effects, use `collectEffect()` in a composable, or `onEffectIssued { }`.

## Build from source

You need JDK 21. The library is built with Kotlin 2.4.21 and Compose Multiplatform 1.12.2.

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
