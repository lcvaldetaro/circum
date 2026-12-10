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
expect inline fun <reified CIP : CircumViewModel> circumIntentProcessor(
    initialState: Any? = null,
    initialCommand: Any? = null,
): CIP

/**
 * Returns the current platform time in milliseconds.
 *
 * @return The current time in milliseconds.
 */
expect fun circumCurrentTimeMillis(): Long

/**
 * Reissues the last state among a list of [CircumIntentProcessor]s by looking at their timestamps.
 *
 * @param listOfCircumIntentProcessors The list of intent processors to check.
 */
fun reissueLastState (listOfCircumIntentProcessors: List<CircumIntentProcessor<out Any, out Any, CircumEffect>>) {
    var timeStamp = 0L
    var lastCircumIntentProcessor: CircumIntentProcessor<out Any, out Any, CircumEffect>? = null
    listOfCircumIntentProcessors.forEach { circumIntentProcessor ->
        if (circumIntentProcessor.lastStateTimeStamp >= timeStamp) {
            timeStamp = circumIntentProcessor.lastStateTimeStamp
            lastCircumIntentProcessor = circumIntentProcessor
        }
    }
    if (lastCircumIntentProcessor != null)
        lastCircumIntentProcessor!!.reissueState()
}
