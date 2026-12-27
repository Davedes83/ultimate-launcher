package app.ultimatelauncher.glance.view

import app.ultimatelauncher.glance.GlanceButton
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap

/** A text with a symbol before it. [label] is for people who can't see it. */
class GlancePart(val text: String, val symbol: GlanceSymbol? = null, val tap: GlanceTap? = null, val label: String? = null)

/** What the user sees at a time: one or two lines, which can have several parts each, and maybe buttons next to them. */
class GlancePage(val id: String, val lines: List<List<GlancePart>>, val buttons: List<GlanceButton> = emptyList())

/** Everything together. The [head] is always there, and the user can swipe through the [pages]. */
class GlanceContent(val head: GlancePart?, val pages: List<GlancePage>)
