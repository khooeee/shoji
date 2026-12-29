package com.khooeee.shoji.ui.sessions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.ui.components.PaperMenu
import com.khooeee.shoji.ui.components.sessionStatus

/** The way back, the session on screen, and Find. Tapping the session's name opens a [menu]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionHeader(
    session: OpenSession?,
    onBack: () -> Unit,
    onFind: () -> Unit,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val notFocusable = Modifier.focusProperties { canFocus = false }
    CenterAlignedTopAppBar(
        navigationIcon = {
            IconButton(onClick = onBack, modifier = notFocusable) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to servers")
            }
        },
        title = { if (session != null) SessionTitle(session, menu) },
        actions = {
            TextButton(onClick = onFind, enabled = session != null, modifier = notFocusable) {
                Text("Find")
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

@Composable
private fun SessionTitle(session: OpenSession, menu: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .focusProperties { canFocus = false }
                .clickable(onClickLabel = "Show sessions") { isMenuOpen = true }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    session.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(
                sessionStatus(session).text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PaperMenu(isOpen = isMenuOpen, onDismiss = { isMenuOpen = false }) { menu { isMenuOpen = false } }
    }
}
