package de.laermwaechter

import android.content.Context
import android.content.Intent
import java.security.MessageDigest
import java.util.UUID

/**
 * Nur die eigene Benachrichtigung darf die Messung starten. Ohne das Merkmal könnte jede andere App
 * die Oberfläche öffnen und damit das Mikrofon einschalten.
 */
object StartToken {
    private const val FILE = "start_token"
    private const val EXTRA = "start_token"

    @Synchronized
    private fun value(context: Context): String {
        val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return sp.getString("t", null) ?: UUID.randomUUID().toString().also { sp.edit().putString("t", it).commit() }
    }

    fun sign(context: Context, intent: Intent): Intent = intent.putExtra(EXTRA, value(context))

    fun isOurs(context: Context, intent: Intent): Boolean {
        val got = intent.getStringExtra(EXTRA) ?: return false
        return MessageDigest.isEqual(got.toByteArray(), value(context).toByteArray())
    }
}
