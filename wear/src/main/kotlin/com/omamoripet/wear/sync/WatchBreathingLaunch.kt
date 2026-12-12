package com.omamoripet.wear.sync

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.omamoripet.wear.MainActivity
import java.util.UUID

/** Only a request consumed by the breathing screen receives a successful reply. */
internal object WatchBreathingLaunch {
    const val EXTRA_REQUEST = "omamori_breathing_request"
    private val main = Handler(Looper.getMainLooper())
    private val pending = mutableMapOf<String, TaskCompletionSource<ByteArray>>()

    fun open(context: Context): Task<ByteArray> {
        val reply = TaskCompletionSource<ByteArray>()
        main.post {
            val id = UUID.randomUUID().toString()
            pending[id] = reply
            main.postDelayed({ pending.remove(id)?.trySetResult(byteArrayOf(0)) }, 6_000L)
            try {
                openActivity(context, id)
            } catch (_: RuntimeException) {
                pending.remove(id)?.trySetResult(byteArrayOf(0))
            }
        }
        return reply.task
    }

    // NEW_TASK は Activity 外 Context / 通知・コンプリケーションの PendingIntent からの起動に必須。Manifest の taskAffinity="" と launchMode=singleTop で Recents の重複は防いでいる。
    @SuppressLint("WearRecents")
    fun openActivity(context: Context, requestId: String? = null) {
        context.startActivity(Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_BREATHING, true)
            if (requestId != null) putExtra(EXTRA_REQUEST, requestId)
        })
    }

    fun consume(id: String?, start: () -> Unit) {
        val reply = if (id == null) null else pending.remove(id) ?: return
        start()
        reply?.trySetResult(byteArrayOf(1))
    }
}
