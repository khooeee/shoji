package com.khooeee.shoji.ui.hosts

import androidx.compose.runtime.Composable
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ui.HostListViewModel
import com.khooeee.shoji.ui.components.RenameSessionDialog

/** The form or dialog for [overlay], if it is one. Menus belong to their rows. */
@Composable
fun HostListDialogs(
    overlay: HostListOverlay?,
    sessions: List<OpenSession>,
    viewModel: HostListViewModel,
    sessionManager: SessionManager,
    onOverlay: (HostListOverlay?) -> Unit,
    onConnect: (HostProfile) -> Unit,
) {
    val close = { onOverlay(null) }
    when (overlay) {
        null, is HostListOverlay.Menu -> Unit

        HostListOverlay.Pairing -> PairingFlow(
            onDismiss = close,
            onEnterByHand = { typed -> onOverlay(HostListOverlay.Editor(server = null, typed = typed)) },
            onPair = viewModel::pair,
            onPaired = { server ->
                close()
                onConnect(server)
            },
        )

        is HostListOverlay.Editor -> ServerEditor(
            server = overlay.server,
            typed = overlay.typed,
            hasPassword = overlay.server != null && viewModel.hasPassword(overlay.server.id),
            onDismiss = close,
            onSave = { server, password ->
                viewModel.save(server, password)
                close()
            },
        )

        is HostListOverlay.Delete -> DeleteServerDialog(
            server = overlay.server,
            onDismiss = close,
            onDelete = {
                viewModel.delete(overlay.server.id)
                close()
            },
        )

        is HostListOverlay.Rename -> RenameSessionDialog(
            session = overlay.session,
            sessions = sessions,
            onDismiss = close,
            onRename = { name ->
                sessionManager.rename(overlay.session.id, name)
                close()
            },
        )
    }
}
