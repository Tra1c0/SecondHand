// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockGeometry
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.clipboard.FlatClipboard
import helium314.keyboard.keyboard.emoji.EmojiPalettesView
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.createToolbarKey
import helium314.keyboard.latin.utils.getEnabledClipboardToolbarKeys
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Stage 115c, part 2: the tool grid, the clipboard and the bottom row of the emoji panel in the Block look, drawn at the size of the
 * reference (1200 px, 3.25 px per dp, so one unit of the preview is 1200 / 390 px): stones in joined columns with the corners of
 * the plate, the lit button "Anpassen", a pressed stone frame by frame on the shadow clock. Pictures go to build/reports/block-style/.
 * Nothing here has been seen on a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockPanelTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val context get() = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
    private val prefs get() = latinIME.prefs()
    private val palette = BlockStyle.palette(BlockStyle.Look.WEIN)
    private val unit = WIDTH / 390f
    private fun u(units: Float) = units * unit

    @Before fun block() {
        animations(false)
        prefs.edit().clear().commit()
        latinIME.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(latinIME, BlockStyle.Look.WEIN.theme).apply()
        reload()
    }

    @After fun restoreDefaults() {
        animations(true)
        prefs.edit().clear().commit()
        reload()
    }

    private fun reload() {
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
        KeyboardIconsSet.instance.loadIcons(context)
    }

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(latinIME.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun advance(ms: Long) = ShadowSystemClock.advanceBy(Duration.ofMillis(ms))

    private fun near(a: Int, b: Int, tolerance: Int = 6) =
        abs(Color.red(a) - Color.red(b)) <= tolerance && abs(Color.green(a) - Color.green(b)) <= tolerance && abs(Color.blue(a) - Color.blue(b)) <= tolerance

    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    private fun assertColour(expected: Int, actual: Int, what: String) = assertTrue(near(expected, actual), "$what: ${hex(actual)}, expected ${hex(expected)}")

    private fun count(picture: Bitmap, box: Rect, colour: Int): Int {
        var n = 0
        for (y in box.top until box.bottom) for (x in box.left until box.right) if (near(picture.getPixel(x, y), colour, 10)) n++
        return n
    }

    private fun midY(view: View) = (view.top + view.bottom) / 2

    private fun save(picture: Bitmap, name: String) =
        File("build/reports/block-style").apply { mkdirs() }.resolve(name).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun boxOf(root: View, view: View): Rect {
        var x = 0; var y = 0; var v: View = view
        while (v !== root) { val p = v.parent as View; x += v.left - p.scrollX; y += v.top - p.scrollY; v = p }
        return Rect(x, y, x + view.width, y + view.height)
    }

    // ---- the tool grid ----

    private val tools = listOf(ToolbarKey.SETTINGS, ToolbarKey.CLIPBOARD, ToolbarKey.UNDO, ToolbarKey.REDO, ToolbarKey.COPY)

    private class Grid(val frame: FrameLayout, val grid: ToolGridView)

    private fun grid(): Grid {
        val grid = ToolGridView(context, null)
        val frame = FrameLayout(context).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        frame.addView(grid, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        grid.open(STRIP, tools.map { ToolGridView.Tool(it) })
        grid.listed.forEach { grid.pill(it)!!.layoutDirection = View.LAYOUT_DIRECTION_LTR }
        relayout(frame)
        return Grid(frame, grid)
    }

    private fun relayout(frame: FrameLayout) {
        var passes = 0
        do {
            frame.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(GRID_HEIGHT, View.MeasureSpec.EXACTLY))
            frame.layout(0, 0, WIDTH, GRID_HEIGHT)
            passes++
        } while ((frame.isLayoutRequested || passes < 2) && passes < 8)
    }

    private fun draw(g: Grid, name: String? = null): Bitmap {
        val picture = Bitmap.createBitmap(WIDTH, GRID_HEIGHT, Bitmap.Config.ARGB_8888)
        g.frame.draw(Canvas(picture))
        if (name != null) save(picture, name)
        return picture
    }

    @Test fun toolsAreJoinedStonesWithTheCornersOfThePlate() {
        val g = grid()
        val picture = draw(g, "grid.png")
        val box = tools.map { boxOf(g.frame, g.grid.pill(it)!!) }
        fun close(expected: Float, actual: Int, what: String, tolerance: Float = 2.5f) =
            assertTrue(abs(expected - actual) <= tolerance, "$what: $actual, expected about $expected")
        // two columns 5 units from the edge with a joint of 2.2 units, rows 56.95 units high, the first 72.9 units below the strip
        close(u(5f), box[0].left, "left column")
        close(WIDTH - u(5f), box[1].right, "right column")
        close(u(2.2f), box[1].left - box[0].right, "joint between the columns")
        close(u(2.2f), box[2].top - box[0].bottom, "joint between the rows")
        close(u(56.95f), box[0].height(), "height of a tool")
        close(STRIP + u(72.925f), box[0].top, "first row", 3f)
        // the fifth tool is alone in its row: as wide as the plate
        close(WIDTH - 2 * u(5f), box[4].width(), "last tool")

        fun at(x: Int, y: Int) = picture.getPixel(x, y)
        val o = 8 // inside a corner of 6 units, outside one of 22
        assertColour(palette.key, at(box[0].right - 6, box[0].centerY()), "stone")
        assertColour(palette.ground, at(box[0].right + 3, box[0].centerY()), "joint")
        assertColour(palette.ground, at(box[0].left + o, box[0].top + o), "outer corner top left")
        assertColour(palette.ground, at(box[1].right - o, box[1].top + o), "outer corner top right")
        assertColour(palette.key, at(box[0].right - o, box[0].top + o), "inner corner")
        assertColour(palette.key, at(box[2].left + o, box[2].top + o), "inner corner of the second row")
        assertColour(palette.ground, at(box[4].left + o, box[4].bottom - o), "outer corner bottom left")
        assertColour(palette.ground, at(box[4].right - o, box[4].bottom - o), "outer corner bottom right")
        assertColour(palette.key, at(box[4].left + o, box[4].top + o), "inner corner of the last tool")
        assertColour(palette.ground, at(WIDTH / 2, box[0].top - 4), "ground above the plate")
        // the icon is lit, 49.6 units from the start of the first column and 32.4 from the start of the second; the text is ink
        fun icon(b: Rect, centre: Float) = Rect(b.left + u(centre - 12).toInt(), b.centerY() - u(12f).toInt(), b.left + u(centre + 12).toInt(), b.centerY() + u(12f).toInt())
        assertTrue(count(picture, icon(box[0], 49.6f), palette.lit) > 60, "lit icon in the first column")
        assertTrue(count(picture, icon(box[1], 32.375f), palette.lit) > 60, "lit icon in the second column")
        assertTrue(count(picture, Rect(box[0].left + u(76f).toInt(), box[0].top, box[0].right, box[0].bottom), palette.ink) > 60, "ink text")
        val text = g.grid.pill(ToolbarKey.SETTINGS)!!
        close(u(14.5f), text.textSize.toInt(), "text size", 1.5f)

        // "Anpassen": a lit pill 38 units high in the middle, centred 46.15 units below the strip
        val edit = g.frame.findViewById<Button>(R.id.agent_tool_grid_edit)
        val e = boxOf(g.frame, edit)
        close(WIDTH / 2f, e.centerX(), "centre of the button")
        close(u(38f), e.height(), "height of the button")
        close(STRIP + u(46.15f), e.centerY(), "centre of the button", 3f)
        assertColour(palette.lit, at(e.left + u(8f).toInt(), e.centerY()), "button")
        assertTrue(count(picture, e, palette.onLit) > 60, "dark text on the button")
    }

    @Test fun aPressedToolRoundsAndTheLightRunsOutFromTheFinger() {
        val g = grid() // opened without animations: this is about the pressed stone, not the way the grid comes up (stage 131, BlockStripTest)
        animations(true)
        val pill = g.grid.pill(ToolbarKey.UNDO)!!
        val stone = pill.background as BlockPanel.Stone
        val b = boxOf(g.frame, pill)
        val o = 8
        pill.drawableHotspotChanged(u(20f), pill.height / 2f)
        pill.isPressed = true
        advance(40)
        val early = draw(g)
        assertTrue(stone.lightNow > 0f && stone.lightNow < 1f, "light after 40 ms: ${stone.lightNow}")
        assertColour(palette.lit, early.getPixel(b.left + u(20f).toInt(), b.centerY()), "light at the finger")
        assertColour(palette.key, early.getPixel(b.right - 4, b.centerY()), "far side before the light reaches it")
        advance(200)
        val full = draw(g, "grid-pressed.png")
        assertEquals(1f, stone.lightNow)
        assertEquals(1f, stone.inkNow)
        assertColour(palette.lit, full.getPixel(b.right - 4, b.centerY()), "far side, lit")
        assertColour(palette.ground, full.getPixel(b.left + o, b.top + o), "round corner of the pressed stone")
        assertColour(palette.onLit, pill.currentTextColor, "dark text")

        pill.isPressed = false
        advance(120)
        draw(g)
        assertTrue(stone.lightNow > 0f && stone.lightNow < 1f, "light on the way back: ${stone.lightNow}")
        advance(400)
        val rest = draw(g)
        assertEquals(0f, stone.lightNow)
        assertEquals(0f, stone.inkNow)
        assertColour(palette.key, rest.getPixel(b.left + o, b.top + o), "corner back")
        assertColour(palette.ink, pill.currentTextColor, "text back")
    }

    @Test fun aQuickTapStillShowsItsLight() {
        animations(true)
        val g = grid()
        val pill = g.grid.pill(ToolbarKey.REDO)!!
        val stone = pill.background as BlockPanel.Stone
        pill.isPressed = true
        pill.isPressed = false // at once: the press lasts its 100 ms all the same
        advance(80)
        draw(g)
        val held = stone.lightNow
        assertTrue(held > 0.5f, "light while the tap is held: $held")
        advance(BlockPanel.HOLD - 80 + 120)
        draw(g)
        assertTrue(stone.lightNow > 0f && stone.lightNow < held, "light going: ${stone.lightNow}")
        advance(400)
        draw(g)
        assertEquals(0f, stone.lightNow)
    }

    @Test fun withoutAnimationsAPressShowsAtOnce() {
        val g = grid()
        val pill = g.grid.pill(ToolbarKey.COPY)!!
        val stone = pill.background as BlockPanel.Stone
        pill.isPressed = true
        draw(g)
        assertEquals(1f, stone.lightNow)
        assertColour(palette.onLit, pill.currentTextColor, "dark text at once")
        pill.isPressed = false
        draw(g)
        assertEquals(0f, stone.lightNow)
        assertColour(palette.ink, pill.currentTextColor, "text back at once")
    }

    @Test fun theOutlineOfAToolInTheBarLiesInsideTheStone() {
        val stone = BlockPanel.Stone(context, palette, 0, BlockPanel.TOOL_PRESSED_RADIUS)
        stone.stroke = palette.onLit
        stone.setBounds(0, 0, 400, 170)
        val picture = Bitmap.createBitmap(400, 170, Bitmap.Config.ARGB_8888).apply { eraseColor(palette.ground) }
        stone.draw(Canvas(picture))
        // 1.5 units wide, all of it inside the edge (centred on the edge, the parent's clip would take its outer half)
        assertColour(palette.onLit, picture.getPixel(1, 85), "outline at the edge")
        assertColour(palette.onLit, picture.getPixel(u(1.5f).toInt() - 1, 85), "outline 1.5 units in")
        assertColour(palette.key, picture.getPixel(u(1.5f).toInt() + 2, 85), "stone after the outline")
    }

    // ---- the clipboard ----

    private class Cards(val list: RecyclerView, val frame: FrameLayout, val texts: Map<View, TextView>, var count: Int)

    /** A list of [count] cards as the clipboard builds them (two columns, styled and placed like ClipboardAdapter does). */
    private fun cards(count: Int, image: Bitmap? = null): Cards {
        val colors = Settings.getValues().mColors
        val list = RecyclerView(context).apply {
            layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)
            itemAnimator = null
        }
        val side = assertNotNull(FlatClipboard.listSide(list, colors))
        list.setPadding(side, FlatClipboard.listTop(list, colors)!!, side, 0)
        list.addItemDecoration(assertNotNull(FlatClipboard.cornerKeeper(colors)))
        class Holder(view: View) : RecyclerView.ViewHolder(view)
        val texts = HashMap<View, TextView>()
        val frame = FrameLayout(context).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; addView(list) }
        val result = Cards(list, frame, texts, count)
        list.adapter = object : RecyclerView.Adapter<Holder>() {
            override fun getItemCount() = result.count
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
                val card = LayoutInflater.from(parent.context).inflate(R.layout.clipboard_entry_key, parent, false)
                val text = card.findViewById<TextView>(R.id.clipboard_entry_text_content)
                val picture = card.findViewById<ImageView>(R.id.clipboard_entry_image_content)
                card.findViewById<View>(R.id.clipboard_entry_pinned_icon).visibility = View.GONE
                if (image != null) {
                    picture.setImageBitmap(image)
                    picture.visibility = View.VISIBLE
                } else picture.visibility = View.GONE
                FlatClipboard.styleCard(card, text, picture, colors, parent.width)
                if (image != null) FlatClipboard.squareImage(picture, parent.width, 2, 2 * side, colors)
                texts[card] = text
                return Holder(card)
            }
            override fun onBindViewHolder(holder: Holder, position: Int) {
                texts[holder.itemView]!!.text = "Linsencurry $position"
                FlatClipboard.placeCard(holder.itemView, holder.layoutPosition, 2)
            }
        }
        layOut(result)
        return result
    }

    private fun layOut(c: Cards) = repeat(2) {
        c.frame.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY))
        c.frame.layout(0, 0, WIDTH, 900)
    }

    private fun drawCards(c: Cards, name: String? = null): Bitmap {
        val picture = Bitmap.createBitmap(WIDTH, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(palette.ground) }
        c.frame.draw(Canvas(picture))
        if (name != null) save(picture, name)
        return picture
    }

    private fun cornersAt(c: Cards, position: Int) =
        ((c.list.layoutManager!!.findViewByPosition(position) ?: error("no card at $position")).background as BlockPanel.Stone).corners

    @Test fun clipboardCardsAreJoinedStonesAndTheFirstRowTakesThePlateCorners() {
        val c = cards(6)
        val cards = (0 until c.list.childCount).map(c.list::getChildAt).sortedBy { it.top * 10000 + it.left }
        assertEquals(6, cards.size)
        fun close(expected: Float, actual: Int, what: String) = assertTrue(abs(expected - actual) <= 2.5f, "$what: $actual, expected about $expected")
        close(u(5f), cards[0].left, "left column")
        close(WIDTH - u(5f), cards[1].right, "right column")
        close(u(2.2f), cards[1].left - cards[0].right, "joint between the columns")
        close(u(2.2f), cards[2].top - cards[0].bottom, "joint in a column")
        close(u(4.55f), cards[0].top, "first cards below the label")
        val text = c.texts[cards[0]]!!
        close(u(15f), text.textSize.toInt(), "text size")
        assertColour(palette.ink, text.currentTextColor, "card text")

        val picture = drawCards(c, "clipboard-cards.png")
        fun at(x: Int, y: Int) = picture.getPixel(x, y)
        val o = 8
        assertColour(palette.key, at(cards[0].right - 6, midY(cards[0])), "card")
        assertColour(palette.ground, at(cards[0].left + o, cards[0].top + o), "outer corner top left")
        assertColour(palette.ground, at(cards[1].right - o, cards[1].top + o), "outer corner top right")
        assertColour(palette.key, at(cards[0].right - o, cards[0].top + o), "inner corner of a first card")
        assertColour(palette.key, at(cards[2].left + o, cards[2].top + o), "inner corner of a second card")
        assertColour(palette.ground, at(cards[0].right + 3, midY(cards[0])), "joint")

        // under the finger: lit, dark text
        cards[3].isPressed = true
        val pressed = drawCards(c)
        assertColour(palette.lit, pressed.getPixel(cards[3].right - 6, midY(cards[3])), "pressed card")
        assertColour(palette.onLit, c.texts[cards[3]]!!.currentTextColor, "text of a pressed card")
    }

    @Test fun cardsThatChangePlaceWithoutBeingBoundAgainTakeTheCornersOfTheirNewPlace() {
        val c = cards(6)
        drawCards(c)
        assertEquals(BlockPanel.TOP_START, cornersAt(c, 0))
        assertEquals(BlockPanel.TOP_END, cornersAt(c, 1))
        val first = c.list.layoutManager!!.findViewByPosition(0)!!
        val second = c.list.layoutManager!!.findViewByPosition(1)!!
        // a new clip at the start: the old first cards move down, they are not bound again
        c.count = 7
        c.list.adapter!!.notifyItemInserted(0)
        layOut(c)
        drawCards(c)
        assertTrue(c.list.layoutManager!!.findViewByPosition(1) === first, "the old first card is now the second")
        assertEquals(BlockPanel.TOP_END, cornersAt(c, 1), "the old first card at the end of the first row")
        assertTrue(c.list.layoutManager!!.findViewByPosition(2) === second)
        assertEquals(0, cornersAt(c, 2), "the old second card in the second row")
        assertEquals(BlockPanel.TOP_START, cornersAt(c, 0), "the new card")
        // the first two go: the cards below move up into the first row
        c.count = 5
        c.list.adapter!!.notifyItemRangeRemoved(0, 2)
        layOut(c)
        val picture = drawCards(c, "clipboard-cards-moved.png")
        assertEquals(BlockPanel.TOP_START, cornersAt(c, 0), "moved up to the start")
        assertEquals(BlockPanel.TOP_END, cornersAt(c, 1), "moved up to the end")
        assertEquals(0, cornersAt(c, 2))
        val top = c.list.layoutManager!!.findViewByPosition(0)!!
        assertColour(palette.ground, picture.getPixel(top.left + 8, top.top + 8), "drawn with the outer corner")
    }

    @Test fun fromAndroid13TheStoneItselfClipsThePicture() {
        val c = cards(2, Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) })
        val card = c.list.layoutManager!!.findViewByPosition(0)!!
        val image = card.findViewById<ImageView>(R.id.clipboard_entry_image_content)
        assertTrue(card.clipToOutline)
        val outline = android.graphics.Outline()
        card.background!!.getOutline(outline)
        assertTrue(outline.canClip(), "the stone's outline clips")
        assertTrue(!image.clipToOutline, "no second clip of the picture")
    }

    @Test fun clipboardHeaderHasStonesAWideTitleAndADimLabel() {
        val colors = Settings.getValues().mColors
        val container = LayoutInflater.from(context).inflate(R.layout.strip_container, null) as ViewGroup
        container.findViewById<View>(R.id.suggestion_strip_view).visibility = View.GONE
        container.findViewById<View>(R.id.emoji_tab_strip).visibility = View.GONE
        val strip = container.findViewById<LinearLayout>(R.id.clipboard_strip)
        val keys = getEnabledClipboardToolbarKeys(latinIME.prefs()).map { createToolbarKey(context, it) }
        FlatClipboard.buildHeader(strip, keys, colors) { }
        container.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(STRIP, View.MeasureSpec.EXACTLY))
        container.layout(0, 0, WIDTH, STRIP)
        val back = strip.findViewById<ImageButton>(R.id.agent_clipboard_back)
        val title = strip.findViewById<TextView>(R.id.agent_clipboard_title)
        val b = boxOf(container, back)
        fun close(expected: Float, actual: Int, what: String) = assertTrue(abs(expected - actual) <= 3f, "$what: $actual, expected about $expected")
        close(u(24.54f), b.centerX(), "centre of the back key")
        close(u(36f), b.width(), "back key")
        close(u(56.2f), boxOf(container, title).left, "start of the title")
        close(u(21f), title.textSize.toInt(), "title size")
        close(WIDTH - u(6.3f), boxOf(container, keys.last()).right, "end of the last key")
        val picture = Bitmap.createBitmap(WIDTH, STRIP, Bitmap.Config.ARGB_8888).apply { eraseColor(palette.ground) }
        container.draw(Canvas(picture))
        save(picture, "clipboard-header.png")
        assertColour(palette.key, picture.getPixel(b.centerX(), b.top + 6), "back key")
        assertColour(palette.ink, title.currentTextColor, "title")
        assertTrue(count(picture, b, palette.ink) > 20, "ink arrow")

        // the label above the list
        val view = LinearLayout(context)
        val bottomRow = View(context)
        val height = FlatClipboard.arrangeList(view, bottomRow, colors)
        close(u(26f), height, "label band")
        val label = view.findViewById<TextView>(R.id.agent_clipboard_section)
        assertColour(palette.dim, label.currentTextColor, "label")
        close(u(13f), label.textSize.toInt(), "label size")
        assertEquals(View.GONE, bottomRow.visibility)
    }

    // ---- the bottom row of the emoji panel ----

    @Test fun theBottomRowOfTheEmojiPanelIsAPlateOfStones() {
        val switcher = KeyboardSwitcher.getInstance()
        val input = switcher.onCreateInputView(latinIME, true)
        switcher.reloadMainKeyboard()
        val emoji = input.findViewById<EmojiPalettesView>(R.id.emoji_palettes_view)
        emoji.startEmojiPalettes(switcher.mainKeyboardView!!.keyVisualAttribute, EditorInfo(), latinIME.mKeyboardActionListener)
        val row = emoji.findViewById<MainKeyboardView>(R.id.bottom_row_keyboard)
        assertNotNull(row.blockPainter, "the bottom row has the painter of the Block look")
        val keyboard = row.keyboard!!
        val width = keyboard.mOccupiedWidth
        val height = keyboard.mOccupiedHeight
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        row.layout(0, 0, width, height)
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(palette.ground) }
        row.invalidateAllKeys()
        row.draw(Canvas(picture))
        save(picture, "emoji-bottom-row.png")
        val keys = keyboard.sortedKeys.filter { !it.isSpacer }
        val first = keys.minBy { it.x }
        val last = keys.maxBy { it.x + it.width }
        val stones = setOf(palette.key, palette.functionalKey, palette.lit)
        // every key stands on a stone of the palette; the plate of one row has its four outer corners round
        keys.forEach { k ->
            val c = picture.getPixel(k.x + k.width / 2, k.y + (k.height * 0.12f).toInt())
            assertTrue(stones.any { near(it, c) }, "stone of ${k.code}: ${hex(c)}")
        }
        // the stones as the painter lays them out: a plate of one row, its four outer corners round, the inner ones small
        val unit = width / BlockStyle.UNIT_WIDTH
        val boxes = keyboard.sortedKeys.map {
            BlockGeometry.Box(it.x.toFloat(), it.y.toFloat(), it.width.toFloat(), it.height.toFloat(), spacer = it.isSpacer,
                digit = it.code in '0'.code..'9'.code, functional = it.hasFunctionalBackground())
        }
        val cells = BlockGeometry.cells(boxes, width.toFloat(), height.toFloat(), unit)
        fun stoneOf(key: helium314.keyboard.keyboard.Key) =
            BlockGeometry.stone(assertNotNull(cells[keyboard.sortedKeys.indexOf(key)], "cell of ${key.code}"), unit)
        val a = stoneOf(first)
        val b = stoneOf(last)
        assertTrue(a.left < unit * 8 && b.right > width - unit * 8, "the plate spans the row: ${a.left}..${b.right} of $width")
        val o = 8 // outside a corner of 22 units, inside one of 6
        fun at(x: Float, y: Float) = picture.getPixel(x.toInt(), y.toInt())
        fun stone(c: Int) = stones.any { near(it, c) }
        assertColour(palette.ground, at(a.left + o, a.top + o), "outer corner top left")
        assertColour(palette.ground, at(a.left + o, a.bottom - o), "outer corner bottom left")
        assertColour(palette.ground, at(b.right - o, b.top + o), "outer corner top right")
        assertColour(palette.ground, at(b.right - o, b.bottom - o), "outer corner bottom right")
        // where a square stone would be: the same distance in from the edges along the sides is stone
        assertTrue(stone(at(a.left + u(22f), a.top + 3)), "stone along the top: ${hex(at(a.left + u(22f), a.top + 3))}")
        assertTrue(stone(at(a.left + 3, a.centerY())), "stone along the side: ${hex(at(a.left + 3, a.centerY()))}")
        assertTrue(stone(at(a.right - o, a.top + o)), "inner corner of the first stone: ${hex(at(a.right - o, a.top + o))}")
        assertTrue(stone(at(b.left + o, b.bottom - o)), "inner corner of the last stone: ${hex(at(b.left + o, b.bottom - o))}")
    }
}

private const val WIDTH = 1200
private const val STRIP = 130
private const val GRID_HEIGHT = 1300

/** The card of a picture on Android 9: without LatinIME (it does not start in this test environment before Android 13). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], qualifiers = "w369dp-h821dp-520dpi")
class BlockPanelBeforeAndroid13Test {
    private val app = RuntimeEnvironment.getApplication()

    @After fun restoreDefaults() {
        app.prefs().edit().clear().commit()
        Settings.getInstance().loadSettings(app, Locale.GERMANY, InputAttributes(EditorInfo(), false, app.packageName))
    }

    @Test fun aPictureIsClippedOnItsOwnSoThatItStaysInsideTheStone() {
        Settings.init(app)
        FlatPreset(app, BlockStyle.Look.WEIN.theme).apply()
        Settings.getInstance().loadSettings(app, Locale.GERMANY, InputAttributes(EditorInfo(), false, app.packageName))
        val colors = Settings.getValues().mColors
        val context = ContextThemeWrapper(app, R.style.KeyboardTheme_Flat)
        val list = RecyclerView(context).apply { layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL) }
        val side = assertNotNull(FlatClipboard.listSide(list, colors), "Block look")
        val card = LayoutInflater.from(context).inflate(R.layout.clipboard_entry_key, list, false)
        val text = card.findViewById<TextView>(R.id.clipboard_entry_text_content)
        val image = card.findViewById<ImageView>(R.id.clipboard_entry_image_content)
        card.findViewById<View>(R.id.clipboard_entry_pinned_icon).visibility = View.GONE
        FlatClipboard.styleCard(card, text, image, colors, WIDTH)
        FlatClipboard.placeCard(card, 0, 2)
        image.setImageBitmap(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) })
        image.visibility = View.VISIBLE
        FlatClipboard.squareImage(image, WIDTH, 2, 2 * side, colors)
        card.measure(View.MeasureSpec.makeMeasureSpec(WIDTH / 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        card.layout(0, 0, card.measuredWidth, card.measuredHeight)
        assertTrue(image.width > 100, "a picture as wide as the card: ${image.width}")
        // the stone's own shape cannot clip a view here
        val stoneOutline = android.graphics.Outline()
        card.background!!.getOutline(stoneOutline)
        assertTrue(!stoneOutline.isEmpty, "the stone has an outline")
        assertTrue(!stoneOutline.canClip(), "the stone's outline does not clip before Android 13")
        // the picture clips itself, with the corner a pressed card has, so that it never shows beyond the stone
        assertTrue(image.clipToOutline)
        val outline = android.graphics.Outline()
        image.outlineProvider.getOutline(image, outline)
        assertTrue(outline.canClip(), "the picture's outline clips")
        val bounds = Rect()
        assertTrue(outline.getRect(bounds))
        assertEquals(Rect(0, 0, image.width, image.height), bounds)
        val unit = WIDTH / 390f
        assertTrue(abs(outline.radius - BlockPanel.CARD_PRESSED_RADIUS * unit) < 1f, "corner of the picture: ${outline.radius}")
    }
}
