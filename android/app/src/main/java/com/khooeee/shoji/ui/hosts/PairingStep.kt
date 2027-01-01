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
 * Leaving the screen stops asking. Extra choices go [above] or [below] the field.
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
    externalBusy: Boolean = false,
    externalProblem: String? = null,
    onClearExternalProblem: () -> Unit = {},
    above: @Composable (isBusy: Boolean) -> Unit = {},
    below: @Composable (isBusy: Boolean) -> Unit = {},
) {
    var isSubmitting by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val isBusy = isSubmitting || externalBusy
    val shownProblem = problem ?: externalProblem
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }

    fun goOn() {
        if (isBusy || !isComplete) return
        isSubmitting = true
        problem = null
        onClearExternalProblem()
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
                isSubmitting = false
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
        above(isBusy)
        FormGroup(footer = help) {
            FormField(
                label = label,
                value = typed,
                onValueChange = {
                    problem = null
                    onClearExternalProblem()
                    onTyped(it)
                },
                placeholder = placeholder,
                onEnter = ::goOn,
                keyboardType = keyboardType,
                capitalization = capitalization,
                isEnabled = !isBusy,
                focus = focus,
            )
        }
        shownProblem?.let { FormProblem(it) }
        below(isBusy)
    }
}
