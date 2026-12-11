package com.nidoham.terminal.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color as AndroidColor
import android.os.IBinder
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nidoham.terminal.TerminalService
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

@Composable
fun TerminalScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }
    var terminalSession by remember { mutableStateOf<TerminalSession?>(null) }
    var service by remember { mutableStateOf<TerminalService.TerminalBinder?>(null) }
    var statusMessage by remember { mutableStateOf("Connecting") }
    var fontSize by remember { mutableStateOf(14) }

    val listener = remember {
        object : TerminalService.Listener {
            override fun onBootstrapStatusChanged(message: String) {
                statusMessage = message
            }

            override fun onBootstrapFailed(message: String) {
                statusMessage = "Bootstrap failed: $message"
            }

            override fun onSessionReady(session: TerminalSession) {
                terminalSession = session
                terminalView?.attachSession(session)
                statusMessage = "Session attached"
            }

            override fun onSessionUpdated(session: TerminalSession) {
                terminalView
                    ?.takeIf { it.currentSession === session }
                    ?.onScreenUpdated()
            }

            override fun onSessionFinished(session: TerminalSession) {
                statusMessage = "Session exited (${session.exitStatus})"
                terminalView
                    ?.takeIf { it.currentSession === session }
                    ?.onScreenUpdated()
            }

            override fun onCursorStateChanged(enabled: Boolean) {
                terminalView?.setTerminalCursorBlinkerState(enabled, false)
            }
        }
    }

    val connection = remember(context, listener) {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val terminalBinder = binder as? TerminalService.TerminalBinder ?: return
                service = terminalBinder
                terminalBinder.attachListener(listener)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                terminalSession = null
                statusMessage = "Terminal service disconnected"
            }
        }
    }

    DisposableEffect(context, connection, listener) {
        val bound = context.bindService(
            Intent(context, TerminalService::class.java),
            connection,
            Context.BIND_AUTO_CREATE,
        )
        if (!bound) {
            statusMessage = "Unable to connect to terminal service"
        }
        onDispose {
            terminalView?.setTerminalCursorBlinkerState(false, false)
            service?.detachListener(listener)
            if (bound) context.unbindService(connection)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .background(Color.Black)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = statusMessage,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = if (statusMessage.startsWith("Bootstrap failed")) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (statusMessage.startsWith("Bootstrap failed")) {
                TextButton(onClick = { service?.retryBootstrap() }) {
                    Text("Retry")
                }
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 20.dp, bottom = 8.dp),
            color = Color.Black,
            shape = RoundedCornerShape(12.dp),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    TerminalView(viewContext, null).apply {
                        isFocusable = true
                        isFocusableInTouchMode = true
                        setBackgroundColor(AndroidColor.BLACK)
                        setTerminalViewClient(createTerminalViewClient(viewContext, this))
                        setTextSize(fontSize)
                        setTerminalCursorBlinkerRate(500)
                        terminalView = this
                        terminalSession?.let(::attachSession)
                    }
                },
                update = { view ->
                    if (view.currentSession !== terminalSession) {
                        terminalSession?.let(view::attachSession)
                    }
                    view.setTextSize(fontSize)
                },
            )
        }
    }
}

private fun createTerminalViewClient(context: Context, view: TerminalView) =
    object : TerminalViewClient {
        override fun onScale(scale: Float): Float = scale

        override fun onSingleTapUp(event: MotionEvent) {
            val inputMethodManager =
                context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            view.requestFocus()
            view.post {
                inputMethodManager.showSoftInput(view, 0)
            }
        }

        override fun shouldBackButtonBeMappedToEscape(): Boolean = false

        override fun shouldEnforceCharBasedInput(): Boolean = true

        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

        override fun isTerminalViewSelected(): Boolean = true

        override fun copyModeChanged(copyMode: Boolean) = Unit

        override fun onKeyDown(keyCode: Int, event: KeyEvent, session: TerminalSession): Boolean = false

        override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = false

        override fun onLongPress(event: MotionEvent): Boolean = false

        override fun readControlKey(): Boolean = false

        override fun readAltKey(): Boolean = false

        override fun readShiftKey(): Boolean = false

        override fun readFnKey(): Boolean = false

        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean = false

        override fun onEmulatorSet() {
            view.setTerminalCursorBlinkerState(true, false)
        }

        override fun logError(tag: String, message: String) {
            Log.e(tag, message)
        }

        override fun logWarn(tag: String, message: String) {
            Log.w(tag, message)
        }

        override fun logInfo(tag: String, message: String) {
            Log.i(tag, message)
        }

        override fun logDebug(tag: String, message: String) {
            Log.d(tag, message)
        }

        override fun logVerbose(tag: String, message: String) {
            Log.v(tag, message)
        }

        override fun logStackTraceWithMessage(tag: String, message: String, exception: Exception) {
            Log.e(tag, message, exception)
        }

        override fun logStackTrace(tag: String, exception: Exception) {
            Log.e(tag, exception.message, exception)
        }
    }
