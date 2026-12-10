package club.gepetto.circum

import androidx.compose.runtime.Composable
import org.koin.compose.koinInject
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual fun circumCurrentTimeMillis(): Long =
    (NSDate().timeIntervalSince1970 * 1000.0).toLong()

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
