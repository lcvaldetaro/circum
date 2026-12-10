@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package club.gepetto.circum

import androidx.compose.runtime.Composable
import org.koin.compose.koinInject

/**
 * Injects or retrieves the [CircumViewModel] instance of type [CIP].
 *
 * @param initialState An optional initial state for the processor.
 * @param initialCommand An optional initial command to execute.
 * @return The resolved instance of [CIP].
 */
@Composable
actual inline fun <reified CIP : CircumViewModel> circumIntentProcessor(
    initialState: Any?,
    initialCommand: Any?,
): CIP {
    val cm = koinInject<CIP>()
    if (initialCommand != null) (cm as CircumIntentProcessor<Any, Any, Any>).sendIntentCommand(initialCommand)
    if (initialState != null) (cm as CircumIntentProcessor<Any, Any, Any>).setState(initialState)
    return cm
}

/**
 * External JS function to get the current timestamp.
 *
 * @return The current timestamp as a Double.
 */
@kotlin.JsFun("() => Date.now()")
private external fun dateNow(): Double

/**
 * Returns the current platform time in milliseconds.
 *
 * @return The current time in milliseconds.
 */
actual fun circumCurrentTimeMillis(): Long = dateNow().toLong()
