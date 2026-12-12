package com.sovetchik.platform
import android.content.SharedPreferences
import java.util.UUID
object Identity { fun installId(p: SharedPreferences): String = p.getString("install_id", null) ?: UUID.randomUUID().toString().also { p.edit().putString("install_id", it).apply() } }
