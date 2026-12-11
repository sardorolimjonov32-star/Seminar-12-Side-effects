# Part A — Theory answers: Side-effects

These are study answers in concise wording. Read them, make sure you can explain them, and adapt the wording to your own understanding before submitting.

## 1. Side-effects and the composable body

A side-effect is an operation that changes something outside the composable's UI description, such as making a network request, writing analytics, registering a listener or changing an external object. A composable can recompose whenever observed state changes, and recomposition can happen many times. Compose may also abandon an attempted composition and start again. Therefore, a normal function call in the composable body is not guaranteed to run exactly once. Putting `loadProfile()` there can start duplicate requests, and logging there can create duplicate analytics events. An effect is a controlled way to perform work in connection with the Composition lifecycle. Data loading normally belongs in a ViewModel/repository: the ViewModel owns screen data and business logic, exposes state to the UI, and supports unidirectional data flow (state flows to UI; user events flow back to the owner).

## 2. Choose the API

| Need | API |
|---|---|
| Call a suspend function while the composable is in the Composition | `LaunchedEffect` |
| Launch a coroutine from a callback such as `onClick` | `rememberCoroutineScope` |
| Read the latest value inside an effect without restarting it | `rememberUpdatedState` |
| Register a listener and remove it afterwards | `DisposableEffect` |
| Publish Compose state to code Compose does not manage | `SideEffect` |
| Turn Flow, LiveData or RxJava into Compose State | `produceState` (Flow can also be collected with its dedicated collection API) |
| Recompose less often than the input changes | `derivedStateOf` |
| Turn Compose State into a Flow | `snapshotFlow` |

## 3. LaunchedEffect with pulseRateMs

1. It starts when the call enters the Composition for the first time with that key.
2. When `pulseRateMs` changes from 3000 to 1000, the old coroutine is cancelled and a new one starts with the new delay. The animation loop then uses 1000 ms.
3. When the composable leaves the Composition, the coroutine is cancelled. `isActive` is true while the coroutine is active and becomes false after cancellation, so the loop must stop. The MiniComposition example's `effect(100) cancelled` represents the same cancellation on key change or leaving Composition.

## 4. Constant LaunchedEffect key

`LaunchedEffect(true)` is suspicious when the effect reads values that can change, because the coroutine does not restart when those values change. It can keep using a value captured by the original composition. A constant key is appropriate for one-time work tied to the composable's presence, such as waiting on a splash screen before invoking a timeout callback (use `rememberUpdatedState` if the callback may change). For the user ID example:

```kotlin
LaunchedEffect(userId) {
    api.sendHello(userId)
}
```

The key ensures the old request coroutine is cancelled and a new one is launched when `userId` changes.

## 5. rememberCoroutineScope and snackbar

`LaunchedEffect` is a composable API and must be called from a composable body, not from an event callback. `rememberCoroutineScope()` returns a `CoroutineScope` remembered for that call site; its job is cancelled when that composable leaves the Composition. A click handler can use it to launch suspend work:

```kotlin
val scope = rememberCoroutineScope()
Button(onClick = {
    scope.launch {
        snackbarHostState.showSnackbar("Hello")
    }
}) {
    Text("Show snackbar")
}
```

`showSnackbar` is a suspend function, so it must run inside a coroutine. Use `LaunchedEffect` for work caused by the composable appearing or by effect keys changing. Use `rememberCoroutineScope` for work caused by a user action such as a click.

## 6. rememberUpdatedState

An effect can capture the callback object that existed when its coroutine started. If the parent later supplies a new lambda, the running coroutine still holds the old one. `rememberUpdatedState(onTimeout)` provides a stable State holder whose value is updated on recomposition, so the coroutine can call the latest callback without restarting its delay. Making `onTimeout` an effect key would cancel and restart the timer every time the lambda identity changes. The model's captured v1 versus updatedState v3 output demonstrates that the captured version remains old while the state holder exposes the latest value.

## 7. DisposableEffect cleanup

A registered observer holds a reference to the lifecycle and can continue receiving events after the screen no longer needs it. If it is not removed, it can leak the observer or trigger unwanted work. `onDispose` must be included in the `DisposableEffect` block as its cleanup clause; it runs when the key changes or the effect leaves Composition. If a resource needs no cleanup, an empty `onDispose` is usually a sign that another API may be more suitable, such as `LaunchedEffect` for coroutine work or `SideEffect` for publishing a value. Correct version:

```kotlin
DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
        Log.d("Lifecycle", "event=$event")
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
    }
}
```

## 8. MiniDisposable output

Expected output:

```text
A.addObserver(observer)
A.removeObserver(observer)
B.addObserver(observer)
B.removeObserver(observer)
```

The second `screen("A")` has the same key, so the existing effect is retained and nothing is printed. When the key changes to B, Compose disposes the A effect first, then starts the B effect. Leaving Composition disposes B.

## 9. SideEffect

`SideEffect` runs after a successful composition has been applied/committed. A direct call in the composable body can execute during an attempted composition that Compose later discards, so an external analytics library could receive a value from UI that was never committed. In the attempt model: a direct call with `commits=false` still makes the external call; `SideEffect` with `commits=false` does not run; `SideEffect` with `commits=true` runs after commit. `SideEffect` does not take keys: it runs after every successful recomposition at that call site.

## 10. produceState

`produceState` launches a producer coroutine and exposes its `value` as Compose `State`. The producer starts when the composable enters Composition and is cancelled when it leaves; when a key changes, the old producer is cancelled and a new one starts. State conflates equal values: assigning a value equal to the current value does not create a new observable state change, so it does not cause another recomposition. `loadNetworkImage` starts with a lowercase letter because it returns a value (`State`), rather than being a UI-emitting composable that follows the uppercase naming convention used for types.

## 11. Implement produceState using effects

```kotlin
@Composable
fun <T> myProduceState(
    initialValue: T,
    key: Any?,
    producer: suspend MutableState<T>.() -> Unit
): State<T> {
    val result = remember { mutableStateOf(initialValue) }
    LaunchedEffect(key) {
        result.producer()
    }
    return result
}
```

The remembered mutable state stores the produced value. `LaunchedEffect` runs the suspend producer and ties its coroutine to Composition. If `key` changes, the old producer is cancelled and the new producer starts. A production-quality implementation may need to reset the remembered state to `initialValue` when the key changes, depending on the intended behavior.

## 12. derivedStateOf for scroll-to-top

Reading `firstVisibleItemIndex` directly makes the composable observe every index change, even though the button only cares whether the index is greater than zero. `derivedStateOf` calculates the Boolean result and only invalidates consumers when that result changes. `remember` keeps the derived state object stable instead of creating a new one on each recomposition. For indexes `0, 0, 1, 2, 3, 4, 5, 3, 1, 0`, a direct read observes 9 transitions between successive observations (after the initial value), while the Boolean threshold changes only three times: false→true at 1, true→false at 0 at the end, and the initial false state is established at the beginning. In a count that counts changes after the initial composition, the derived value changes twice; some lecture models count the initial derived evaluation as the third observation. The important point is that the Boolean changes far less often than the index.

## 13. When derivedStateOf is overhead

For `fullName`, every meaningful input change also changes the resulting string. `derivedStateOf` therefore provides no filtering benefit and adds overhead. Use a normal expression:

```kotlin
val fullName = "$firstName $lastName"
```

Use `derivedStateOf` when inputs change more frequently than the derived result, and the result changes less often than its inputs. Caution: do not use it merely because a value is derived; use it only when it meaningfully reduces downstream recompositions.

## 14. Voice-message waveform

Use `derivedStateOf` only if the source amplitudes update frequently but the UI needs a less frequently changing derived result (for example, a threshold or a summarized state). Do not use it when amplitudes are already precomputed, because there is no expensive/high-frequency state filtering to do; when the waveform is static, because nothing changes; or when it is updated manually by `LaunchedEffect`/`animate*` at the rate the UI should display, because another derived-state layer does not reduce useful updates.

## 15. snapshotFlow pipeline

`snapshotFlow` observes Compose State reads inside its block and emits a Flow when the observed result changes. It is cold because its block is evaluated and collection begins separately for each collector; it does not run until collected. `map` transforms each index to `index > 0`; `distinctUntilChanged` suppresses repeated equal Boolean values; `filter { it }` keeps only true values. `collect` is inside `LaunchedEffect` so collection is a coroutine tied to the list screen's Composition lifecycle. For `0, 0, 1, 2, 5, 3, 0, 0, 1, 4`, the Boolean stream is `false, false, true, true, true, true, false, false, true, true`. After distinctness and filtering, two true emissions remain, so two events are sent (one for each crossing from index 0 to an index above 0).

## 16. Effect keys and restarts

Assume the effect reads `owner` and `tick`, tick changes from 1 through 4, and owner changes from A to B only at tick 3:

| Keys | Restarts | Explanation |
|---|---|---|
| `[]` | No restart | Incorrect if the effect needs the latest owner; it can keep a stale A value. |
| `[owner]` | One restart, when A becomes B | Correct if only owner determines the effect's work. Tick changes do not restart it. |
| `[owner, tick]` | Restarts on every tick change (and the owner change) | Correct values, but inefficient if tick is not actually a resource/effect dependency. |

The key rule is to include values that determine the effect's lifecycle or resource registration. If a changing callback only needs to be read at the latest moment, use `rememberUpdatedState` instead of making it a key.

## 17. Lifecycle observer keys

`lifecycleOwner` must be a `DisposableEffect` key because the observer is registered on that owner's lifecycle and must be removed from the old owner and registered on the new one. `onStart` and `onStop` callbacks can be wrapped in `rememberUpdatedState`; their current-state holders are not keys because changing callback lambdas should not require unregistering and re-registering the lifecycle observer. If `lifecycleOwner` is omitted as a key, the observer can remain attached to the old owner. Key Point: include every value that changes which resource the effect uses; use `rememberUpdatedState` for values that should be read fresh without restarting the effect.

## 18. Four bugs in ChatScreen

1. `viewModel.markOpened(userId)` is called directly in the composable body and can run repeatedly. Move it into `LaunchedEffect(userId)` or handle the event in the ViewModel.
2. `LaunchedEffect(true)` captures `onClose`; if the callback changes, it can call a stale lambda. Use `rememberUpdatedState(onClose)` and keep a constant key for the one-time delay.
3. `DisposableEffect(owner)` registers an observer but has no `onDispose`. Remove the observer in `onDispose`.
4. `LaunchedEffect(Unit)` is called inside `onClick`, which is invalid. Use `scope.launch { send() }` with `rememberCoroutineScope`.

Corrected sketch:

```kotlin
@Composable
fun ChatScreen(userId: String, onClose: () -> Unit, viewModel: ChatViewModel) {
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    val currentOnClose by rememberUpdatedState(onClose)

    LaunchedEffect(userId) { viewModel.markOpened(userId) }
    LaunchedEffect(Unit) {
        delay(5_000)
        currentOnClose()
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ -> }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    Button(onClick = { scope.launch { send() } }) { Text("Send") }
}
```

`send()` and `ChatViewModel` above represent the app's own function and ViewModel.

## 19. Summary table and examples

| API | When it runs | Cleanup | Restarts / updates on | Example |
|---|---|---|---|---|
| `LaunchedEffect` | When it enters Composition | Coroutine cancelled on key change or leaving | Effect keys change | Load screen data or run splash delay |
| `rememberCoroutineScope` | Scope is created at the call site; work starts when launched | Scope cancelled when call site leaves | Not automatically restarted by keys | Show snackbar from a click |
| `rememberUpdatedState` | State holder is updated on recomposition | No external cleanup | Its stored value updates without restarting the effect | Latest navigation callback in a timer |
| `DisposableEffect` | When it enters Composition | `onDispose` runs on key change or leaving | Effect keys change | Register/unregister lifecycle observer |
| `SideEffect` | After every successful composition commit | No cleanup | Every successful recomposition | Publish a value to analytics |
| `produceState` | Producer starts when it enters Composition | Producer coroutine cancelled on key change or leaving | Keys change; produced value updates State | Convert repository result to UI state |
| `derivedStateOf` | Derived value is evaluated when read and dependencies change | No cleanup | Recomputes from dependencies; consumers update when result changes | Show scroll-to-top only after index 0 |
| `snapshotFlow` | When collected; observes snapshot reads | Collection coroutine cancelled with its owner | Emits when observed result changes | Send analytics when scroll crosses a threshold |

