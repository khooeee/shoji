package com.khooeee.shoji.ui.hosts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.khooeee.shoji.pairing.PairingProblem
import com.khooeee.shoji.ui.forms.FormField
import com.khooeee.shoji.ui.forms.FormGroup
import com.khooeee.shoji.ui.forms.FormProblem
import com.khooeee.shoji.ui.forms.FormScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * One screen of pairing: a field to fill in, and a button that asks the machine before going on.
 * Leaving the screen stops asking. Whatever else there is to choose goes [below].
 */
@Composable
fun PairingStep(
    title: String,
    label: String,
    placeholder: String,
    help: String,
    action: String,
    typed: String,
    onTyped: (String) -> Unit,
    keyboardType: KeyboardType,
    capitalization: KeyboardCapitalization,
    isComplete: Boolean,
    submit: suspend () -> Unit,
    onBack: () -> Unit,
    isLaterStep: Boolean = false,
    below: @Composable (isBusy: Boolean) -> Unit = {},
) {
    var isBusy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }

    fun goOn() {
        if (isBusy || !isComplete) return
        isBusy = true
        problem = null
        scope.launch {
            try {
                submit()
            } catch (e: CancellationException) {
                throw e
            } catch (e: PairingProblem) {
                problem = e.message
            } catch (e: Exception) {
                problem = "Couldn't pair: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                isBusy = false
            }
        }
    }

    FormScreen(
        title = title,
        action = action,
        canGoOn = isComplete,
        onAction = ::goOn,
        onBack = onBack,
        isBusy = isBusy,
        isLaterStep = isLaterStep,
    ) {
        // The field loses the focus while it is off, so take it back after a wrong try.
        LaunchedEffect(isBusy) { if (!isBusy) focus.requestFocus() }
        FormGroup(footer = help) {
            FormField(
                label = label,
                value = typed,
                onValueChange = onTyped,
                placeholder = placeholder,
                onEnter = ::goOn,
                keyboardType = keyboardType,
                capitalization = capitalization,
                isEnabled = !isBusy,
                focus = focus,
            )
        }
        problem?.let { FormProblem(it) }
        below(isBusy)
    }
}
