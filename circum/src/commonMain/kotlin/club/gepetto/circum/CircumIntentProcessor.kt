package club.gepetto.circum

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.State
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

open class CircumIntentProcessor<STATE: Any, INTENT: Any, EFFECT: Any>: CircumViewModel() {
    internal var lastStateTimeStamp = 0L

    private val stateStack  = ArrayDeque<STATE>(emptyList())
    private val stateChannel = Channel<STATE>(Channel.CONFLATED)
    private val effectChannel = Channel<EFFECT>(Channel.CONFLATED)
    //private val intentChannel = Channel<INTENT>(Channel.UNLIMITED)
    private val stateChannelFlow = stateChannel.receiveAsFlow()// .distinctUntilChanged()
    private val effectChannelFlow = effectChannel.receiveAsFlow() //.distinctUntilChanged()
    private lateinit var lastIntent: INTENT
    private lateinit var lastEffect: EFFECT
    private lateinit var stateJob : Job
    private lateinit var effectJob: Job

    /**
     * Collects the state flow as a Compose State.
     *
     * @param initialState The initial state to use if no state is present in the stack.
     * @return The Compose State representing the state flow.
     */
    @Composable
    fun collectState(initialState: STATE) : State<STATE> {
        val state =  peekStateStack(0) ?: initialState
        return stateChannelFlow.collectAsState(initial = state)
    }

    /**
     * Collects the effect flow as a Compose State.
     *
     * @return The Compose State representing the effect flow.
     */
    @Composable
    fun collectEffect() : State<EFFECT?> {
        return effectChannelFlow.collectAsState(null)
    }

    /**
     * Called when the ViewModel is cleared. Closes the state and effect channels.
     */
    override fun onCleared () {
        super.onCleared()
        stateChannel.close()
        effectChannel.close()
        //intentChannel.close()
    }

    /**
     * Callback invoked when an intent command is received.
     *
     * @param intent The intent to process.
     * @param state The current state from the state stack.
     */
    open fun onIntentCommand(intent: INTENT, state: STATE?) {}

    /**
     * Registers a callback to be invoked when the state is updated.
     *
     * @param reissueLastStateIfActivityReconfigured Whether to reissue the last state if the activity was reconfigured.
     * @param stateObserver The callback invoked when a new state is emitted.
     */
    fun onStateUpdated(reissueLastStateIfActivityReconfigured: Boolean = true, stateObserver: (STATE) -> Unit) {
        if (::stateJob.isInitialized) {
            stateJob.cancel()
            viewModelScope.launch {
                stateJob.join()
                if (reissueLastStateIfActivityReconfigured)
                    reissueState()
                observeStateFlow(stateObserver)
            }
        }
        else {
            observeStateFlow(stateObserver)
        }
    }

    /**
     * Internal method to observe the state flow and trigger the state observer.
     *
     * @param stateObserver The callback to invoke when a new state is emitted.
     */
    private fun observeStateFlow(stateObserver: (STATE) -> Unit) {
        stateJob = viewModelScope.launch {
            try {
                stateChannelFlow.collect { state ->
                    stateObserver(state)
                }
            }
            catch (e: Exception) { /* TODO */ }
        }
    }

    /**
     * Registers a callback to be invoked when an effect is issued.
     *
     * @param effectObserver The callback invoked when a new effect is emitted.
     */
    fun onEffectIssued(effectObserver: (EFFECT) -> Unit) {
        if (::effectJob.isInitialized) {
            effectJob.cancel()
            viewModelScope.launch {
                effectJob.join()
                observeEffectFlow(effectObserver)
            }
        }
        else {
            observeEffectFlow(effectObserver)
        }
    }

    /**
     * Internal method to observe the effect flow and trigger the effect observer.
     *
     * @param effectObserver The callback to invoke when a new effect is emitted.
     */
    private fun observeEffectFlow(effectObserver: (EFFECT) -> Unit) {
        effectJob = viewModelScope.launch {
            try { effectChannelFlow.onEach(effectObserver).collect() } catch (e: Exception) { }
        }
    }

    /**
     * Executes the given action with the last processed intent.
     *
     * @param intent The action to execute.
     */
    fun withIntentCommand(intent: (INTENT?) -> Unit) {
        intent(if (::lastIntent.isInitialized) lastIntent else null)
    }

    /**
     * Computes a new intent using the last processed intent and sends it.
     *
     * @param intent The function to compute the next intent.
     */
    fun sendIntentCommand(intent: (INTENT?) -> INTENT) {
        sendIntentCommand(intent(if (::lastIntent.isInitialized) lastIntent else null))
    }

    /*
    suspend fun newSendIntentCommand(intent: INTENT) {
        intentChannel.send(intent)
    }

    fun sendIntentCommandSync(intent: INTENT) {
        viewModelScope.launch { newSendIntentCommand(intent) }
    }

    suspend fun observeIntents(intentFunction: (INTENT) -> Unit) {
        for (intent in intentChannel) {
            try {
                onIntentCommand(intent, peekStateStack())
            }
            catch (e: Exception) {
                println("Circum ERROR: Crashed sending intent (${intent})")
                e.printStackTrace()
            }
        }
    }
     */

    /**
     * Sends an intent command for processing.
     *
     * @param intent The intent to process.
     */
    fun sendIntentCommand(intent: INTENT) {
        lastIntent = intent
        CoroutineScope(Dispatchers.Main).launch {
            try {
                onIntentCommand(intent, peekStateStack())
            }
            catch (e: Exception) {
                println("Circum ERROR: Crashed sending intent (${intent})")
                e.printStackTrace()
            }
        }
    }

    /**
     * Pushes a new state onto the state stack.
     *
     * @param state The state to push.
     */
    fun pushStateStack(state: STATE) {
        stateStack.addLast(state)
    }

    /**
     * Pops the current state and sets a new state or returns to the previous state.
     *
     * @param newState An optional new state to set.
     */
    fun popState(newState: STATE? = null) {
        popStateStack()
        val state = popStateStack()
        if (newState != null)
            setState(newState)
        else
        if (state != null)
            setState(state)
    }

    /**
     * Pops states from the stack down to a specific index.
     *
     * @param index The index in the stack to pop down to.
     * @param newState An optional new state to set.
     * @return The state at the target index, or null if out of bounds.
     */
    fun popStateTo(index: Int, newState: STATE? = null) : STATE? {
        val oldState = peekStateStack(index)

        popStateStack()
        var count = index

        while (count-- > 0)
            popStateStack()

        if (newState != null)
            setState(newState)
        else
        if (oldState != null)
            setState(oldState)

        return oldState
    }

    /**
     * Pops states from the stack until the specified state is reached.
     *
     * @param newState The target state to pop back to.
     */
    fun popStateTo(newState: STATE? = null) {
        var oldState = peekStateStack(0)

        while (oldState != null && oldState != newState) {
            popStateStack()
            oldState = peekStateStack(0)
        }

        popStateStack()

        if (oldState != null)
            setState(oldState)
    }

    /**
     * Pops the top state from the state stack.
     *
     * @return The popped state, or null if the stack is empty.
     */
    fun popStateStack() : STATE? {
        if (stateStack.isEmpty())
            return null
        return stateStack.removeLast()
    }

    /**
     * Peeks at a state in the stack at the specified index relative to the top.
     *
     * @param index The index relative to the top of the stack (0 is top).
     * @return The state at the specified index, or null if out of bounds.
     */
    fun peekStateStack(index : Int = 0) : STATE? {
        val newIndex = stateStack.size - 1 - index
        if ( newIndex < 0) return null
        return stateStack[newIndex]
    }

    /**
     * Clears all states from the state stack.
     */
    fun clearStateStack() { stateStack.clear() }

    /**
     * Removes a specific state from the state stack.
     *
     * @param state The state to remove.
     */
    fun clearStateFromStack(state: STATE) { stateStack.remove(state)}

    /**
     * Removes a list of states from the state stack.
     *
     * @param states The list of states to remove.
     */
    fun clearStatesFromStack(states: List<STATE>) { stateStack.removeAll(states)}

    /**
     * Replays and emits all states in the state stack from top to bottom, emptying the stack.
     */
    fun replayStates() {
        var state: STATE? = popStateStack()
        while (state != null) {
            emitState(state)
            state = popStateStack()
        }
    }

    /**
     * Reissues the specified state, or the top state of the stack if none is specified.
     *
     * @param state The optional state to reissue.
     */
    fun reissueState(state: STATE? = null) {
        if (state != null)
            emitState(state)
        else
            peekStateStack()?.let { emitState(it) }
    }

    /**
     * Executes the given action with the current state.
     *
     * @param state The action to execute.
     */
    fun withState(state: (STATE?) -> Unit) {
        state(peekStateStack())
    }

    /**
     * Computes a new state using the current state and sets it.
     *
     * @param newState The function to compute the next state.
     */
    fun setState(newState: (STATE?) -> STATE) {
        setState(newState(peekStateStack()))
    }

    /**
     * Sets a new state, pushing it onto the stack and emitting it.
     *
     * @param state The new state to set.
     */
    fun setState(state: STATE) {
        pushStateStack(state)
        emitState(state)
    }

    /**
     * Emits a state without modifying the state stack, updating the timestamp.
     *
     * @param state The state to emit.
     */
    internal fun emitState(state: STATE) {
        lastStateTimeStamp = circumCurrentTimeMillis()

        viewModelScope.launch {
            stateChannel.send(state)
        }
    }

    /**
     * Executes the given action with the last issued effect.
     *
     * @param effect The action to execute.
     */
    fun withEffect(effect: (EFFECT?) -> Unit) {
        effect(if (::lastEffect.isInitialized) lastEffect else null)
    }

    /**
     * Computes a new effect using the last issued effect and sends it.
     *
     * @param effect The function to compute the next effect.
     */
    fun sendEffect(effect: (EFFECT?) -> EFFECT) {
        sendEffect(effect(if (::lastEffect.isInitialized) lastEffect else null))
    }

    /**
     * Sends/emits a side effect.
     *
     * @param effect The effect to send.
     */
    fun sendEffect(effect: EFFECT) {
        viewModelScope.launch {
            effectChannel.send(effect)
        }
    }
}
