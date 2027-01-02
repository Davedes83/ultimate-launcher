package app.ultimatelauncher.sidedock

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import androidx.core.view.isInvisible
import com.android.app.animation.Interpolators.EMPHASIZED_DECELERATE
import com.android.launcher3.R
import kotlin.math.roundToInt

/** The icons in the dynamic panel, and a button to choose them. */
@SuppressLint("ViewConstructor")
internal class SideDockGrid(context: Context, private val look: SideDockLook, private val listener: Listener) : ViewGroup(context) {

    interface Listener {
        fun onOpen(item: SideDockItem, icon: View)
        fun onEdit()
        fun onCloseFolder()

        /** The user holds an icon. From now on [onMove] gets where the finger is on the screen. */
        fun onLift(cell: View, x: Float, y: Float)
        fun onMove(x: Float, y: Float)

        /** Returns whether the icon was dropped outside of the dock. */
        fun onDrop(): Boolean
        fun onChange(old: List<SideDockItem>, new: List<SideDockItem>)
    }

    private val density = resources.displayMetrics.density
    private val iconSize = (look.iconSize * density).roundToInt()
    private val cellWidth = maxOf(iconSize + 2 * dp(10), if (look.hasNames) dp(76) else 0)
    val cellHeight = iconSize + 2 * dp(8) + if (look.hasNames) dp(NAME_DP) else 0

    private val cells = mutableListOf<Cell>()
    private val editButton = Cell(createEditIcon(), context.getString(R.string.edit_label), null).apply { contentDescription = context.getString(R.string.side_dock_edit) }

    /** The first one while a folder is open. */
    private val backButton = Cell(createRoundIcon(R.drawable.ic_back), context.getString(R.string.side_dock_folder_close), null)

    /** What's in front of the icons. They don't move while a folder is open. */
    private val before get() = if (isFolder) 1 else 0
    private val count get() = before + cells.size + if (isFolder) 0 else 1
    private val columns get() = look.columns.coerceIn(1, count)

    private var lifted: Cell? = null
    private var chosen: Cell? = null

    var items: List<SideDockItem> = emptyList()
        set(value) {
            val isSame = value.size == field.size && value.zip(field).all { (new, old) -> new.isLike(old) }
            field = value
            // An icon that the user is moving would disappear
            if (isSame && childCount > 0 || lifted != null) return
            if (childCount > 0 && value == cells.map { it.item }) return requestLayout()
            removeAllViews()
            cells.clear()
            value.mapTo(cells) { Cell(it.createIcon(context, look, iconSize), it.name, it) }
            if (isFolder) addView(backButton)
            cells.forEach(::addView)
            if (!isFolder) addView(editButton)
            grow(growth)
        }

    /** Whether the [items] are the ones of a folder. */
    private var isFolder = false

    fun show(items: List<SideDockItem>, isFolder: Boolean) {
        if (isFolder != this.isFolder) {
            if (lifted != null) return
            this.isFolder = isFolder
            chooseNothing()
            removeAllViews()
            cells.clear()
        }
        this.items = items
    }

    /** How far the dock has come out, from 0 to 1. The icons come one after the other. */
    private var growth = 0f

    init {
        items = emptyList()
    }

    private fun dp(size: Int) = (size * density).roundToInt()

    private fun createEditIcon() = createRoundIcon(R.drawable.ic_plus)

    private fun createRoundIcon(@DrawableRes symbol: Int): Drawable {
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ColorUtils.setAlphaComponent(look.textColor, 0x1F))
        }
        val plus = context.getDrawable(symbol)!!.mutate().apply { setTint(look.textColor) }
        return LayerDrawable(arrayOf(circle, plus)).apply {
            setLayerSize(0, iconSize * 3 / 4, iconSize * 3 / 4)
            setLayerGravity(0, Gravity.CENTER)
            setLayerSize(1, iconSize * 2 / 5, iconSize * 2 / 5)
            setLayerGravity(1, Gravity.CENTER)
        }
    }

    // Places

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY)
        val height = MeasureSpec.makeMeasureSpec(cellHeight, MeasureSpec.EXACTLY)
        repeat(childCount) { getChildAt(it).measure(width, height) }
        val rows = (count + columns - 1) / columns
        setMeasuredDimension(columns * cellWidth, rows * cellHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (isFolder) backButton.placeAt(0) else editButton.placeAt(cells.size)
        cells.forEachIndexed { index, cell -> cell.placeAt(before + index) }
    }

    private fun Cell.placeAt(index: Int) {
        val x = index % this@SideDockGrid.columns * cellWidth
        val y = index / this@SideDockGrid.columns * cellHeight
        layout(x, y, x + cellWidth, y + cellHeight)
    }

    /** Moves the cells to where they belong now. */
    private fun rearrange() {
        val before = cells.associateWith { it.left + it.translationX to it.top + it.translationY }
        cells.forEachIndexed { index, cell -> cell.placeAt(index) }
        before.forEach { (cell, place) ->
            val (x, y) = place
            if (x == cell.left.toFloat() && y == cell.top.toFloat()) return@forEach
            cell.translationX = x - cell.left
            cell.translationY = y - cell.top
            cell.animate().translationX(0f).translationY(0f).setDuration(200).setInterpolator(EMPHASIZED_DECELERATE)
        }
    }

    // Look

    fun grow(amount: Float) {
        growth = amount
        val count = childCount
        repeat(count) { index ->
            val late = 0.45f * index / count
            val scale = 0.55f + 0.45f * ((amount - late) / (1 - late)).coerceIn(0f, 1f)
            getChildAt(index).run {
                scaleX = scale
                scaleY = scale
            }
        }
    }

    // Choosing with the finger that pulled the dock out

    /** Makes the icon at this place larger. Returns whether it's another one than before. */
    fun choose(x: Float, y: Float): Boolean = setChosen((if (isFolder) cells + backButton else cells).firstOrNull { x >= it.left && x < it.right && y >= it.top && y < it.bottom })

    fun chooseNothing() {
        setChosen(null)
    }

    private fun setChosen(cell: Cell?): Boolean {
        if (cell === chosen) return false
        chosen?.enlarge(false)
        cell?.enlarge(true)
        chosen = cell
        return cell != null
    }

    /** Returns false if there's no chosen icon. */
    fun openChosen(): Boolean {
        val cell = chosen ?: return false
        chooseNothing()
        cell.performClick()
        return true
    }

    // Moving icons

    private var fingerX = 0f
    private var fingerY = 0f

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        fingerX = ev.rawX
        fingerY = ev.rawY
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent) = lifted != null

    @SuppressLint("ClickableViewAccessibility") // The settings have buttons for the same
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val cell = lifted ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                listener.onMove(ev.rawX, ev.rawY)
                val column = (ev.x / cellWidth).toInt().coerceIn(0, columns - 1)
                val row = (ev.y / cellHeight).toInt().coerceAtLeast(0)
                val index = (row * columns + column).coerceIn(0, cells.lastIndex)
                if (cells.indexOf(cell) != index) {
                    cells.remove(cell)
                    cells.add(index, cell)
                    rearrange()
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> drop(cell)
        }
        return true
    }

    private fun lift(cell: Cell): Boolean {
        lifted = cell
        // The dock doesn't scroll now
        parent.requestDisallowInterceptTouchEvent(true)
        listener.onLift(cell, fingerX, fingerY)
        cell.isInvisible = true
        return true
    }

    private fun drop(cell: Cell) {
        lifted = null
        cell.isInvisible = false
        if (listener.onDrop()) {
            cells.remove(cell)
            removeView(cell)
        }
        val old = items
        items = cells.mapNotNull { it.item }
        // They may have been loaded again in the meantime
        if (items.map { it.action } != old.map { it.action }) listener.onChange(old, items)
    }

    /** An icon, with its name below it if the user wants that. */
    private inner class Cell(icon: Drawable, name: String, val item: SideDockItem?) : LinearLayout(context) {
        private val picture = ImageView(context).apply {
            // The icon gets the size of the view, whatever its own is
            scaleType = ImageView.ScaleType.FIT_XY
            setImageDrawable(icon)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            contentDescription = name
            val mask = GradientDrawable().apply {
                cornerRadius = 18 * density
                setColor(Color.WHITE)
            }
            background = RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(look.textColor, 0x33)), null, mask)
            addView(picture, LayoutParams(iconSize, iconSize))
            if (look.hasNames) addView(createName(name), LayoutParams(LayoutParams.MATCH_PARENT, dp(NAME_DP)))
            setOnClickListener {
                when {
                    item != null -> listener.onOpen(item, picture)
                    this === backButton -> listener.onCloseFolder()
                    else -> listener.onEdit()
                }
            }
            if (item != null) setOnLongClickListener { !isFolder && lift(this) }
        }

        private fun createName(name: String) = TextView(context).apply {
            text = name
            setTextColor(look.textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(3), dp(2), dp(3), 0)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun enlarge(isChosen: Boolean) {
            val scale = if (isChosen) 1.28f else 1f
            picture.animate().scaleX(scale).scaleY(scale).setDuration(120).setInterpolator(EMPHASIZED_DECELERATE)
        }
    }

    private companion object {
        /** For two short lines. */
        const val NAME_DP = 32
    }
}
