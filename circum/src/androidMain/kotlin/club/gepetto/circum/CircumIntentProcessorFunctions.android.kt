package club.gepetto.circum

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import org.koin.compose.koinInject
import org.koin.core.context.GlobalContext

/**
 * Extracts a [ComponentActivity] from the given [Context] by traversing context wrappers if necessary.
 *
 * @param context The context to inspect.
 * @return The extracted [ComponentActivity], or null if none is found.
 */
fun extractComponentActivityFromContext(context: Context): ComponentActivity? {
    var currentContext = context
    if (currentContext is ComponentActivity) {
        return currentContext
    } else {
        while (currentContext is ContextWrapper) {
            if (currentContext is ComponentActivity)
                return currentContext
            currentContext = currentContext.baseContext
        }
    }
    return null
}

/**
 * Retrieves a [CircumViewModel] instance of type [CVM] scoped to the current [ComponentActivity].
 *
 * @param context The context to use.
 * @return The resolved [CircumViewModel] instance.
 */
inline fun <reified CVM : CircumViewModel> circumModel(context: Context): CVM {
    val activity = extractComponentActivityFromContext(context)
    requireNotNull(activity) { BAD_CONTEXT }
    return ViewModelProvider(activity).get(CVM::class.java)
}

/**
 * Retrieves a [CircumViewModel] instance of the specified class scoped to the current [ComponentActivity].
 *
 * @param context The context to use.
 * @param intentProcessorClass The class type of the view model.
 * @return The resolved [CircumViewModel] instance.
 */
fun <CVM : CircumViewModel> circumModel(context: Context, intentProcessorClass: Class<CVM>): CVM {
    val activity = extractComponentActivityFromContext(context)
    requireNotNull(activity) { BAD_CONTEXT }
    return ViewModelProvider(activity).get(intentProcessorClass)
}

/**
 * Resolves a [CircumViewModel] of the specified class scoped to the activity and optionally initializes it.
 *
 * @param context The context to use.
 * @param intentProcessorClass The class type of the view model.
 * @param initialCommand An optional initial command to execute.
 * @param initialState An optional initial state to set.
 * @return The resolved [CircumViewModel] instance.
 */
fun <CVM : CircumViewModel> circumIntentProcessor(
    context: Context,
    intentProcessorClass: Class<CVM>,
    initialCommand: Any? = null,
    initialState: Any? = null,
): CVM {
    val cm = circumModel(context, intentProcessorClass)
    if (initialCommand != null) (cm as CircumIntentProcessor<Any, Any, Any>).sendIntentCommand(initialCommand)
    if (initialState != null) (cm as CircumIntentProcessor<Any, Any, Any>).setState(initialState)
    return cm
}

/**
 * Resolves a [CircumViewModel] of type [CVM] scoped to the activity and optionally initializes it.
 *
 * @param context The context to use.
 * @param initialCommand An optional initial command to execute.
 * @param initialState An optional initial state to set.
 * @return The resolved [CircumViewModel] instance.
 */
inline fun <reified CVM : CircumViewModel> circumIntentProcessor(
    context: Context,
    initialCommand: Any? = null,
    initialState: Any? = null,
): CVM {
    val cm = circumModel<CVM>(context)
    if (initialCommand != null) (cm as CircumIntentProcessor<Any, Any, Any>).sendIntentCommand(initialCommand)
    if (initialState != null) (cm as CircumIntentProcessor<Any, Any, Any>).setState(initialState)
    return cm
}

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
    val koin = GlobalContext.getOrNull()
    val cm = if (koin != null) {
        koinInject<CIP>()
    } else {
        val context = LocalContext.current
        val activity = extractComponentActivityFromContext(context)
        requireNotNull(activity) { BAD_CONTEXT }
        ViewModelProvider(activity).get(CIP::class.java)
    }

    if (initialCommand != null) (cm as CircumIntentProcessor<Any, Any, Any>).sendIntentCommand(initialCommand)
    if (initialState != null) (cm as CircumIntentProcessor<Any, Any, Any>).setState(initialState)
    return cm
}

/**
 * Returns the current platform time in milliseconds.
 *
 * @return The current time in milliseconds.
 */
actual fun circumCurrentTimeMillis(): Long = System.currentTimeMillis()

