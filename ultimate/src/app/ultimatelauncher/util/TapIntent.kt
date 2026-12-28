package app.ultimatelauncher.util

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.res.Resources
import android.view.View

@SuppressLint("DiscouragedApi") // Only Android itself knows this number
private val tagId = Resources.getSystem().getIdentifier("pending_intent_tag", "id", "android")

/** What another app wants to happen when this part of its widget is tapped. */
val View.tapIntent get() = getTag(tagId) as? PendingIntent
