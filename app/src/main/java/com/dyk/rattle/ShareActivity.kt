package com.dyk.rattle

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import com.dyk.rattle.data.Source

/** Receives "Share → Rattle" (a payment SMS, a UPI screenshot or a bill photo) and opens Quick entry prefilled. */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = Intent(this, QuickEntryActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("source", Source.SHARE)
        if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { i.putExtra("text", it.take(500)) }
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            if (uri != null && intent.type?.startsWith("image/") == true) {
                i.putExtra("receipt", uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                i.clipData = android.content.ClipData.newRawUri("receipt", uri)
            }
        }
        startActivity(i)
        finish()
    }
}
