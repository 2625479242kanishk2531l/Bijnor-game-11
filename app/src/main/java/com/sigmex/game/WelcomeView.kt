package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * NEW-PLAYER welcome flow (replaces the old "CREATE YOUR ID" box). Runs on top of the 3D lobby scene (LobbyAvatarView) so the
 * player's own character stands there and greets him:
 *   1. WELCOME  the character speaks (typewriter subtitle at the bottom)
 *   2. NAME     nickname card (3 - 16 characters) + LET'S GO
 *   3. ID       the card grows to the middle and shows the nickname + the UID ("keep it safe")
 *   4. PICK     BEGINNER / EXPERIENCED / VETERAN  ->  this is the REAL bot difficulty (easy / normal / hard, same as Settings)
 *   5. CLOSE    key-art + the character's closing line (like the reference video)
 *   6. AGE      TWO-STEP AGE VERIFICATION (Below 18 / 18 or above) - the answer is stored and switches the ad settings
 *   7. OUT      fade to black, then onFinish(name, uid, difficulty, minor) -> MainActivity creates the account and opens the lobby
 * All sizes are in "design units" (640 x 360 screen), 1 unit = height / 360 pixels, so it fits every phone / tablet.
 */
class WelcomeView(ctx: Context) : FrameLayout(ctx) {
    var guideName = "SURVIVOR"
    val uid: String = Store.newUid()
    var onFinish: ((String, String, String, Boolean) -> Unit)? = null   // name, uid, difficulty, minor (true = below 18)
    var onSound: ((String) -> Unit)? = null

    private companion object {
        const val WELCOME = 0; const val NAME = 1; const val ID = 2; const val PICK = 3; const val CLOSE = 4; const val AGE = 5; const val OUT = 6
        const val CHAR_MS = 36L
        const val GOLD = 0xFFFDB913.toInt()
        val TITLES = arrayOf("BEGINNER", "EXPERIENCED", "VETERAN")
        val DESC = arrayOf(arrayOf("Easy bots.", "Learn the basics first."), arrayOf("Normal bots.", "A fair fight."), arrayOf("Hard bots.", "Sharp aim, no mercy."))
        val DIFF = arrayOf("easy", "normal", "hard")
        const val CLOSING = "Now, let's conquer Bijnor together!"
        const val AGE_TITLE = "TWO-STEP AGE VERIFICATION"
        const val AGE_SELECT = "SELECT YOUR AGE"
        val AGE_TEXT = arrayOf("Answering falsely could result in account removal or other consequences.",
            "Age verification only. If you are a minor, you confirm that you have guardian approval.")
        /** words for the dice (random nickname): word + 2-4 digits, always <= 16 characters */
        val NAMES = arrayOf("Bijnori", "Sher", "Veer", "Raja", "Tiger", "Desi", "Shadow", "Rocket", "Ghost", "Thunder", "Cobra", "Falcon",
            "Rebel", "Gabru", "Don", "Ninja", "Wolf", "Baaz", "Toofan", "Yodha", "Sniper", "Viper", "Hunter", "King")
    }

    private val t0 = System.nanoTime()
    private fun now() = (System.nanoTime() - t0) / 1_000_000L

    private var step = WELCOME
    private var stepT0 = 0L
    private var line = ""
    private var lineT0 = 0L
    private var cardT0 = -1L
    private var bgT0 = -1L
    private var name = ""
    private var pick = -1
    private val selA = FloatArray(3)
    private var pressed = -1
    private var errMsg = ""
    private var errT0 = -10_000L
    private var imeBottom = 0
    private var finished = false
    private var ageMinor: Boolean? = null            // the answer of the age step (null = not answered yet)

    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    /** only a tiny blurred copy of the key-art is needed behind the ID card / experience cards (decoded at 1/8 size: no full-size bitmap is kept) */
    private val blur: Bitmap? = try {
        val o = BitmapFactory.Options().apply { inSampleSize = 8 }
        val b = ctx.assets.open("ui/start_screen.jpg").use { BitmapFactory.decodeStream(it, null, o) }
        if (b == null) null else { val t = Bitmap.createScaledBitmap(b, 64, 36, true); if (t !== b) b.recycle(); t }
    } catch (e: Throwable) { null }
    /** the closing key-art (lobby picture) is decoded on a background thread, so the name step never stutters */
    @Volatile private var closeArt: Bitmap? = null
    @Volatile private var closeBlur: Bitmap? = null

    private val nameRect = RectF()
    private val goRect = RectF()
    private val inputRect = RectF()
    private val startRect = RectF()
    private val cardRects = Array(3) { RectF() }
    private val diceRect = RectF()
    private val ageRects = Array(2) { RectF() }

    private val input: EditText

    /** no emoji, control or invisible characters in a nickname (the game fonts cannot draw them); letters of every language (Hindi too), digits and ordinary symbols stay */
    private val cleanFilter = InputFilter { src, start, end, _, _, _ ->
        var bad = false
        for (i in start until end) if (!okChar(src[i])) { bad = true; break }
        if (!bad) null else { val sb = StringBuilder(); for (i in start until end) if (okChar(src[i])) sb.append(src[i]); sb }
    }
    private fun okChar(ch: Char): Boolean {
        val t = Character.getType(ch)
        return t != Character.SURROGATE.toInt() && t != Character.CONTROL.toInt() && t != Character.FORMAT.toInt() &&
            t != Character.OTHER_SYMBOL.toInt() && t != Character.PRIVATE_USE.toInt() && t != Character.UNASSIGNED.toInt()
    }

    init {
        setWillNotDraw(false)
        isFocusableInTouchMode = true          // the welcome view holds the focus, so the keyboard only opens when the nickname field is tapped
        descendantFocusability = FOCUS_BEFORE_DESCENDANTS
        input = EditText(ctx).apply {
            hint = "Nickname"; setHintTextColor(0x66FFFFFF); setTextColor(Color.WHITE)
            typeface = Ui.FONT_BOLD; letterSpacing = 0.03f; isSingleLine = true; maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_DONE       // landscape phones show the system "OK" bar (same as the reference video)
            filters = arrayOf(cleanFilter, InputFilter.LengthFilter(16))
            background = null
            setPadding(0, 0, 0, 0); gravity = Gravity.CENTER_VERTICAL; includeFontPadding = false
            visibility = View.INVISIBLE
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { invalidate() }
                override fun afterTextChanged(s: Editable?) {}
            })
            setOnEditorActionListener { _, _, _ -> submitName(); true }
        }
        addView(input, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // keyboard height: when the keyboard is NOT full-screen the card moves up so the field and the button stay visible
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, ins ->
            val b = ins.getInsets(WindowInsetsCompat.Type.ime()).bottom
            if (b != imeBottom) { imeBottom = b; requestLayout(); invalidate() }
            ins
        }
        say("Welcome to the fun and thrilling Bijnor battlefield!")
        stepT0 = lineT0
        post { requestFocus() }
        Thread {
            try {
                val b = context.assets.open("ui/lobby_bg.jpg").use { BitmapFactory.decodeStream(it) }
                if (b != null) { closeBlur = Bitmap.createScaledBitmap(b, 64, 36, true); closeArt = b; postInvalidate() }
            } catch (e: Throwable) { }
        }.start()
    }

    private fun say(t: String) { line = t; lineT0 = now() }
    private fun ease(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun ca(col: Int, a: Float) = Color.argb((Color.alpha(col) * a).toInt().coerceIn(0, 255), Color.red(col), Color.green(col), Color.blue(col))

    // ------------------------------------------------------------------ layout
    private fun computeName(w: Float, h: Float, s: Float) {
        val cw = 236f * s; val chh = 98f * s
        val cx = w * 0.775f
        var top = (h - (chh + 40f * s)) / 2f - 14f * s
        val btnBottom = top + chh + 40f * s
        if (imeBottom > 0) {
            val avail = h - imeBottom - 6f * s
            if (btnBottom > avail) top += max(avail - btnBottom, -(top - 6f * s))
        }
        nameRect.set(cx - cw / 2f, top, cx + cw / 2f, top + chh)
        goRect.set(cx - 59f * s, nameRect.bottom + 10f * s, cx + 59f * s, nameRect.bottom + 40f * s)
        inputRect.set(nameRect.left + 12f * s, nameRect.top + 31f * s, nameRect.right - 12f * s, nameRect.top + 63f * s)
        val ds = 20f * s
        diceRect.set(inputRect.right - 5f * s - ds, inputRect.centerY() - ds / 2f, inputRect.right - 5f * s, inputRect.centerY() + ds / 2f)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (h > 0) input.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15f * (h / 360f))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val w = (r - l).toFloat(); val h = (b - t).toFloat()
        if (w <= 0f || h <= 0f) return
        val s = h / 360f
        computeName(w, h, s)
        val iw = (inputRect.width() - 76f * s).toInt().coerceAtLeast(10)
        val ih = inputRect.height().toInt().coerceAtLeast(10)
        input.measure(MeasureSpec.makeMeasureSpec(iw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ih, MeasureSpec.EXACTLY))
        val il = (inputRect.left + 10f * s).toInt(); val itop = inputRect.top.toInt()
        input.layout(il, itop, il + iw, itop + ih)
    }

    // ------------------------------------------------------------------ steps
    private fun goName(tm: Long) {
        step = NAME; stepT0 = tm; cardT0 = tm
        say("First, tell me what nickname you would like to use.")
        input.alpha = 0f; input.visibility = View.VISIBLE
        input.animate().alpha(1f).setStartDelay(260L).setDuration(300L).start()
    }

    private fun hideKeyboard() {
        try { (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(windowToken, 0) } catch (_: Throwable) { }
        input.clearFocus(); requestFocus()
    }

    private fun submitName() {
        if (step != NAME) return
        val v = input.text.toString().replace(Regex("\\s+"), " ").trim()
        if (v.length < 3 || v.length > 16) { errMsg = "NAME MUST BE 3 - 16 CHARACTERS"; errT0 = now(); invalidate(); return }
        if (v.none { Character.isLetterOrDigit(it) }) { errMsg = "NAME NEEDS LETTERS OR NUMBERS"; errT0 = now(); invalidate(); return }
        name = v
        hideKeyboard()
        input.animate().cancel(); input.visibility = View.GONE
        val tm = now()
        step = ID; stepT0 = tm; bgT0 = tm
        say("This is your ID card. Keep it safe.")
        onSound?.invoke("tap")
    }

    /** the dice button: a random nickname (word + digits), like the reference video */
    private fun randomName(): String {
        val w = NAMES[Random.nextInt(NAMES.size)]
        val n = w + Random.nextInt(10, 10_000)
        return if (n.length <= 16) n else n.substring(0, 16)
    }

    private fun rollName() {
        if (step != NAME) return
        val n = randomName()
        input.setText(n); input.setSelection(n.length)
        onSound?.invoke("tap")
        invalidate()
    }

    private fun goPick(tm: Long) {
        step = PICK; stepT0 = tm
        say("Pick the option that best meets your needs!")
    }

    /** START pressed: the closing key-art with the character's last line, then the age question */
    private fun startClose() {
        if (step != PICK || pick < 0) return
        val tm = now()
        step = CLOSE; stepT0 = tm
        say(CLOSING)
        onSound?.invoke("tap")
    }

    private fun goAge(tm: Long) { step = AGE; stepT0 = tm }

    private fun chooseAge(minor: Boolean) {
        if (step != AGE || ageMinor != null || now() - stepT0 < 450L) return
        ageMinor = minor
        step = OUT; stepT0 = now()
        onSound?.invoke("tap")
    }

    private fun advance(tm: Long) {
        val typed = line.length * CHAR_MS
        when (step) {
            WELCOME -> if (tm - lineT0 > typed + 1200L) goName(tm)
            ID -> if (tm - lineT0 > typed + 2600L) goPick(tm)
            CLOSE -> if (tm - lineT0 > typed + 1800L) goAge(tm)
            OUT -> if (!finished && tm - stepT0 > 420L) {
                finished = true
                val d = DIFF[pick.coerceIn(0, 2)]
                val minor = ageMinor ?: false
                post { onFinish?.invoke(name, uid, d, minor) }
            }
        }
    }

    // ------------------------------------------------------------------ drawing
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = h / 360f
        val tm = now()
        advance(tm)
        computeName(w, h, s)

        // ID / PICK: soft blurred key-art behind everything (the 3D scene fades out)
        if (bgT0 >= 0L) drawBackdrop(c, w, h, ease((tm - bgT0) / 450f))

        when (step) {
            WELCOME, NAME -> {
                // dark side shade on the right so the card reads on top of the 3D scene
                val sh = if (step == NAME) ease((tm - cardT0) / 380f) else 0f
                if (sh > 0f) {
                    p.style = Paint.Style.FILL
                    p.shader = LinearGradient(w * 0.50f, 0f, w, 0f, 0x00000000, ca(0x88000000.toInt(), sh), Shader.TileMode.CLAMP)
                    c.drawRect(w * 0.50f, 0f, w, h, p); p.shader = null
                }
                drawDialogueBottom(c, w, h, s, tm)
                if (step == NAME) drawNameCard(c, s, tm)
            }
            ID -> { drawIdCard(c, w, h, s, tm); drawDialogueBottom(c, w, h, s, tm) }
            PICK -> { drawDialogueTop(c, w, h, s, tm); drawPick(c, w, h, s, tm) }
            CLOSE -> { drawClose(c, w, h, tm); drawDialogueBottom(c, w, h, s, tm) }
            AGE, OUT -> { drawBackdrop(c, w, h, 1f, closeBlur ?: blur); p.style = Paint.Style.FILL; p.shader = null; p.color = 0x99000000.toInt(); c.drawRect(0f, 0f, w, h, p); drawAge(c, w, h, s, tm) }
        }

        if (step == OUT) {
            p.style = Paint.Style.FILL; p.shader = null
            p.color = Color.argb((255 * ease((tm - stepT0) / 380f)).toInt(), 0, 0, 0)
            c.drawRect(0f, 0f, w, h, p)
        }
        if (!finished) postInvalidateOnAnimation()
    }

    private fun drawBackdrop(c: Canvas, w: Float, h: Float, a: Float, b: Bitmap? = blur) {
        p.style = Paint.Style.FILL; p.shader = null
        if (b != null) {
            val ia = b.width.toFloat() / b.height; val sa = w / h
            val srcW: Float; val srcH: Float
            if (sa >= ia) { srcW = b.width.toFloat(); srcH = b.width / sa } else { srcH = b.height.toFloat(); srcW = b.height * sa }
            val sl = ((b.width - srcW) / 2f).toInt(); val st = ((b.height - srcH) / 2f).toInt()
            p.alpha = (255 * a).toInt()
            c.drawBitmap(b, Rect(sl, st, (sl + srcW).toInt().coerceAtMost(b.width), (st + srcH).toInt().coerceAtMost(b.height)), RectF(0f, 0f, w, h), p)
            p.alpha = 255
        } else { p.color = ca(0xFF120A26.toInt(), a); c.drawRect(0f, 0f, w, h, p) }
        p.shader = LinearGradient(0f, 0f, 0f, h, ca(0x66160A32, a), ca(0xBB05030F.toInt(), a), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null
    }

    /** the character speaks: dark strip at the bottom, gold name + typewriter text, centred */
    private fun drawDialogueBottom(c: Canvas, w: Float, h: Float, s: Float, tm: Long) {
        val bh = 36f * s; val top = h - bh
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf(0x00000000, 0xC4000000.toInt(), 0xC4000000.toInt(), 0x00000000), floatArrayOf(0f, 0.18f, 0.82f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, top, w, h, p); p.shader = null
        speech(c, w, top + bh * 0.62f, s, tm)
    }

    /** same speech at the top (experience step), with the guide badge on the left */
    private fun drawDialogueTop(c: Canvas, w: Float, h: Float, s: Float, tm: Long) {
        val bh = 26f * s; val top = 10f * s
        val ts = 11.5f * s
        p.typeface = Ui.FONT_BOLD; p.textSize = ts; val nw = p.measureText("$guideName:")
        p.typeface = Ui.FONT_MED; val mw = p.measureText(line)
        val total = nw + 6f * s + mw + 34f * s
        val l = (w - total) / 2f
        val a = ease((tm - stepT0) / 400f)
        val r = RectF(l, top, l + total, top + bh)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(r.left, 0f, r.right, 0f, intArrayOf(0x00000000, ca(0xCC000000.toInt(), a), ca(0xCC000000.toInt(), a), 0x00000000), floatArrayOf(0f, 0.12f, 0.88f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(r, p); p.shader = null
        Glow.badge(c, r.left + 20f * s, r.centerY(), 20f * s, s)
        speech(c, w + 34f * s, r.top + bh * 0.66f, s, tm, false)
    }

    private fun speech(c: Canvas, w: Float, base: Float, s: Float, tm: Long, mark: Boolean = true) {
        val ts = 11.5f * s
        val shown = ((tm - lineT0) / CHAR_MS).toInt().coerceIn(0, line.length)
        val nameStr = "$guideName:"
        p.typeface = Ui.FONT_BOLD; p.textSize = ts; p.letterSpacing = 0.02f; val nw = p.measureText(nameStr)
        p.typeface = Ui.FONT_MED; p.letterSpacing = 0f; val mw = p.measureText(line)
        val gap = 6f * s
        val x0 = (w - (nw + gap + mw)) / 2f
        // slanted gold mark
        p.style = Paint.Style.FILL; p.shader = null; p.color = GOLD
        if (mark) c.drawPath(Ui.polygon(x0 - 20f * s, base + 4f * s, x0 - 13f * s, base - ts, x0 - 10f * s, base - ts, x0 - 17f * s, base + 4f * s), p)
        p.textAlign = Paint.Align.LEFT
        p.typeface = Ui.FONT_BOLD; p.textSize = ts; p.letterSpacing = 0.02f
        p.setShadowLayer(3f * s, 0f, 1f * s, 0xFF000000.toInt()); p.color = 0xFFFFC52E.toInt()
        c.drawText(nameStr, x0, base, p)
        p.typeface = Ui.FONT_MED; p.letterSpacing = 0f; p.color = Color.WHITE
        c.drawText(line.substring(0, shown), x0 + nw + gap, base, p)
        p.clearShadowLayer()
    }

    private fun cardPath(r: RectF, cut: Float): Path =
        Ui.polygon(r.left, r.top, r.right - cut, r.top, r.right, r.top + cut, r.right, r.bottom, r.left + cut, r.bottom, r.left, r.bottom - cut)

    private fun drawCardBody(c: Canvas, r: RectF, s: Float, a: Float, hi: Float = 0f) {
        val path = cardPath(r, 12f * s)
        p.style = Paint.Style.FILL; p.shader = null; p.color = Color.argb((120 * a).toInt(), 0, 0, 0)
        val sh = Path(path); sh.offset(0f, 4f * s); c.drawPath(sh, p)
        p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, ca(0xF4301C5A.toInt(), a), ca(0xF40F0A24.toInt(), a), Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        val sv = c.save(); c.clipPath(path)
        p.shader = RadialGradient(r.right, r.bottom, r.width() * 0.75f, ca(0x70A050FF, a), 0x00A050FF, Shader.TileMode.CLAMP)
        c.drawRect(r, p); p.shader = null
        c.restoreToCount(sv)
        p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = (1.4f + 1.6f * hi) * s; p.color = ca(if (hi > 0.01f) 0xFFFFD652.toInt() else 0xCCFDB913.toInt(), a)
        c.drawPath(path, p)
        p.style = Paint.Style.FILL; p.color = ca(GOLD, a)
        c.drawRect(r.left, r.top, r.left + 34f * s, r.top + 2.6f * s, p)       // gold accent top-left
    }

    private fun logo(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        Glow.text(c, "BIJNOR", x, y, 13f * s, ca(0xFFFFD652.toInt(), a), s, Paint.Align.LEFT, skew = -0.18f, outline = ca(0xFF281600.toInt(), a), ow = 1.3f, spacing = 0.08f)
        Glow.text(c, "BATTLE ROYAL & SURVIVAL", x, y + 7f * s, 5.4f * s, ca(0xFFFFFFFF.toInt(), a), s, Paint.Align.LEFT, skew = -0.1f, outline = ca(0xFF050A24.toInt(), a), ow = 0.9f, spacing = 0.12f)
    }

    private fun fitText(txt: String, size: Float, maxW: Float, bold: Boolean = true): Float {
        var sz = size
        p.typeface = if (bold) Ui.FONT_BOLD else Ui.FONT_MED
        p.letterSpacing = 0f
        while (sz > 4f) { p.textSize = sz; if (p.measureText(txt) <= maxW) break; sz -= 0.5f }
        return sz
    }

    private fun drawNameCard(c: Canvas, s: Float, tm: Long) {
        val a = ease((tm - cardT0) / 380f)
        if (a <= 0f) return
        val r = nameRect
        drawCardBody(c, r, s, a)
        logo(c, r.left + 12f * s, r.top + 17f * s, s, a)
        // input box
        val ib = RectF(inputRect)
        val focus = input.hasFocus()
        p.style = Paint.Style.FILL; p.shader = null; p.color = ca(0xB0000000.toInt(), a); c.drawRect(ib, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = (if (focus) 1.8f else 1.1f) * s
        p.color = ca(if (focus) GOLD else 0xFF6B5C8C.toInt(), a); c.drawRect(ib, p)
        p.style = Paint.Style.FILL; p.color = ca(GOLD, a); c.drawRect(ib.left, ib.top, ib.left + 3f * s, ib.bottom, p)
        // counter n/16
        p.typeface = Ui.FONT_MED; p.textSize = 8f * s; p.textAlign = Paint.Align.RIGHT; p.letterSpacing = 0f
        p.color = ca(0xFFB9B2C6.toInt(), a)
        c.drawText("${input.text.length}/16", diceRect.left - 7f * s, ib.centerY() + 3f * s, p)
        p.textAlign = Paint.Align.LEFT
        drawDice(c, diceRect, s, a, pressed == 3)
        // note / error
        val err = tm - errT0 < 2600L
        val txt = if (err) errMsg else "Your first name is free. Changing it later costs ${Store.NAME_CHANGE_DIAMONDS} diamonds."
        val sz = fitText(txt, 7.2f * s, r.width() - 20f * s, false)
        p.textSize = sz; p.textAlign = Paint.Align.CENTER
        p.color = ca(if (err) 0xFFFF6A5A.toInt() else 0xFFCFC4E8.toInt(), a)
        c.drawText(txt, r.centerX(), r.bottom - 11f * s, p)
        p.textAlign = Paint.Align.LEFT
        // LET'S GO
        goldButton(c, goRect, "LET'S GO!", s, a, pressed == 1)
    }

    private fun goldButton(c: Canvas, r0: RectF, label: String, s: Float, a: Float, down: Boolean, gold: Boolean = true) {
        val r = RectF(r0); if (down) r.offset(0f, 2f * s)
        val cut = r.height() * 0.30f
        val path = Ui.polygon(r.left + cut, r.top, r.right, r.top, r.right - cut, r.bottom, r.left, r.bottom)
        p.style = Paint.Style.FILL; p.shader = null; p.color = Color.argb((130 * a).toInt(), 0, 0, 0)
        val sh = Path(path); sh.offset(0f, 3f * s); c.drawPath(sh, p)
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom,
            if (gold) intArrayOf(ca(Ui.GOLD_LIGHT, a), ca(Ui.GOLD, a), ca(Ui.GOLD_DARK, a)) else intArrayOf(ca(0xFFFFFFFF.toInt(), a), ca(0xFFE3E6EA.toInt(), a), ca(0xFFB4BAC3.toInt(), a)),
            null, Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        if (down) { p.color = Color.argb((80 * a).toInt(), 255, 255, 255); c.drawPath(path, p) }
        p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = 1.5f * s; p.color = ca(0xFF3A2200.toInt(), a)
        c.drawPath(path, p)
        p.style = Paint.Style.FILL
        val ts = r.height() * 0.50f
        Glow.text(c, label, r.centerX(), r.centerY() + ts * 0.34f, ts, ca(Ui.INK, a), s, Paint.Align.CENTER, skew = -0.2f, outline = 0, ow = 0f, spacing = 0.05f)
    }

    private fun drawIdCard(c: Canvas, w: Float, h: Float, s: Float, tm: Long) {
        val k = ease((tm - stepT0) / 550f)
        val to = RectF(w / 2f - 150f * s, h * 0.42f - 62f * s, w / 2f + 150f * s, h * 0.42f + 62f * s)
        val from = nameRect
        val r = RectF(from.left + (to.left - from.left) * k, from.top + (to.top - from.top) * k, from.right + (to.right - from.right) * k, from.bottom + (to.bottom - from.bottom) * k)
        drawCardBody(c, r, s, 1f, 0.55f * k)
        // big faint star (watermark)
        val sv = c.save(); c.clipPath(cardPath(r, 12f * s))
        p.style = Paint.Style.FILL; p.shader = null; p.color = Color.argb((26 * k).toInt(), 255, 255, 255)
        c.drawPath(star(r.right - 62f * s, r.centerY() + 4f * s, r.height() * 0.55f), p)
        c.restoreToCount(sv)
        logo(c, r.left + 12f * s, r.top + 17f * s, s, 1f)
        val ca1 = ease((tm - stepT0 - 250L) / 400f)
        if (ca1 > 0f) {
            val nsz = fitText(name, 28f * s, r.width() - 36f * s)
            Glow.text(c, name, r.centerX(), r.top + r.height() * 0.64f, nsz, ca(Color.WHITE, ca1), s, Paint.Align.CENTER, skew = 0f, outline = ca(0xFF1A0E3A.toInt(), ca1), ow = 1.6f, spacing = 0.02f)
            p.typeface = Ui.FONT_MED; p.textSize = 9f * s; p.textAlign = Paint.Align.CENTER; p.letterSpacing = 0.08f
            p.style = Paint.Style.FILL; p.shader = null; p.color = ca(0xFFFFC52E.toInt(), ca1)
            c.drawText("UID  $uid", r.centerX(), r.top + r.height() * 0.84f, p)
            p.textAlign = Paint.Align.LEFT; p.letterSpacing = 0f
        }
    }

    private fun star(cx: Float, cy: Float, R: Float): Path {
        val path = Path(); val ri = R * 0.46f
        for (i in 0 until 10) {
            val ang = -Math.PI / 2 + i * Math.PI / 5
            val rr = if (i % 2 == 0) R else ri
            val x = cx + (cos(ang) * rr).toFloat(); val y = cy + (sin(ang) * rr).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close(); return path
    }

    private fun drawPick(c: Canvas, w: Float, h: Float, s: Float, tm: Long) {
        val pa = ease((tm - stepT0) / 500f)
        val cw = 112f * s; val chh = 186f * s; val gap = 14f * s
        val left0 = (w - (3 * cw + 2 * gap)) / 2f
        val cy = h * 0.5f + 6f * s
        var anySel = 0f
        for (i in 0..2) {
            selA[i] += ((if (pick == i) 1f else 0f) - selA[i]) * 0.22f
            anySel = max(anySel, selA[i])
            val sel = selA[i]
            val cx = left0 + cw / 2f + i * (cw + gap)
            val dy = (1f - pa) * 18f * s
            val r = RectF(cx - cw / 2f, cy - chh / 2f + dy, cx + cw / 2f, cy + chh / 2f + dy)
            cardRects[i].set(r)
            val a = pa * (0.86f + 0.14f * sel)
            val sc = 1f + 0.06f * sel
            val sv = c.save(); c.scale(sc, sc, cx, r.centerY())
            drawCardBody(c, r, s, a, sel)
            drawIcon(c, i, cx, r.top + chh * 0.34f, 30f * s, s, a)
            val tsz = fitText(TITLES[i], 12f * s, cw - 16f * s)
            Glow.text(c, TITLES[i], cx, r.top + chh * 0.69f, tsz, ca(if (sel > 0.5f) 0xFFFFE27A.toInt() else Color.WHITE, a), s, Paint.Align.CENTER, skew = 0f, outline = ca(0xFF120A2A.toInt(), a), ow = 1.2f, spacing = 0.03f)
            if (sel > 0.02f) {
                p.typeface = Ui.FONT_MED; p.textAlign = Paint.Align.CENTER; p.style = Paint.Style.FILL; p.shader = null
                for (k in 0..1) {
                    val dsz = fitText(DESC[i][k], 8.2f * s, cw - 14f * s, false)
                    p.textSize = dsz; p.color = ca(0xFFE0D4F6.toInt(), a * sel)
                    c.drawText(DESC[i][k], cx, r.top + chh * 0.795f + k * 11f * s, p)
                }
                p.textAlign = Paint.Align.LEFT
                p.color = ca(GOLD, a * sel); c.drawRect(cx - 22f * s, r.bottom - 12f * s, cx + 22f * s, r.bottom - 10f * s, p)
            }
            c.restoreToCount(sv)
        }
        // START button + hint (appear once something is selected)
        if (anySel > 0.02f) {
            startRect.set(w / 2f - 63f * s, h - 56f * s, w / 2f + 63f * s, h - 26f * s)
            p.typeface = Ui.FONT_MED; p.textAlign = Paint.Align.CENTER; p.style = Paint.Style.FILL; p.shader = null
            p.textSize = 7.6f * s; p.color = ca(0xFFCFC4E8.toInt(), anySel)
            c.drawText("This sets the bot difficulty. You can change it any time in Settings.", w / 2f, startRect.top - 7f * s, p)
            p.textAlign = Paint.Align.LEFT
            goldButton(c, startRect, "START", s, anySel, pressed == 2)
        } else startRect.setEmpty()
    }

    private fun drawDice(c: Canvas, r0: RectF, s: Float, a: Float, down: Boolean) {
        val r = RectF(r0); if (down) r.offset(0f, 1.2f * s)
        p.style = Paint.Style.FILL; p.shader = null; p.color = ca(GOLD, a)
        c.drawRoundRect(r, 4f * s, 4f * s, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * s; p.color = ca(0xFF3A2200.toInt(), a)
        c.drawRoundRect(r, 4f * s, 4f * s, p)
        p.style = Paint.Style.FILL; p.color = ca(0xFF3A2200.toInt(), a)
        val d = r.width() * 0.25f; val pr = r.width() * 0.08f
        for (pt in arrayOf(-1f to -1f, 1f to -1f, 0f to 0f, -1f to 1f, 1f to 1f)) c.drawCircle(r.centerX() + pt.first * d, r.centerY() + pt.second * d, pr, p)
    }

    /** the closing key-art fades in over the experience cards (same "fit all four corners" rule as the TAP TO BEGIN screen) */
    private fun drawClose(c: Canvas, w: Float, h: Float, tm: Long) {
        val a = ease((tm - stepT0) / 500f)
        val bmp = closeArt
        p.style = Paint.Style.FILL; p.shader = null
        if (bmp == null) { p.color = ca(0xFF120A26.toInt(), a); c.drawRect(0f, 0f, w, h, p); return }
        val ia = bmp.width.toFloat() / bmp.height; val sa = w / h
        val ea = sqrt(ia * sa)
        val srcW: Float; val srcH: Float
        if (ea >= ia) { srcW = bmp.width.toFloat(); srcH = bmp.width / ea } else { srcH = bmp.height.toFloat(); srcW = bmp.height * ea }
        val zoom = 1f + 0.05f * ease((tm - stepT0) / 4000f)
        val vw = srcW / zoom; val vh = srcH / zoom
        val sl = (bmp.width - vw) / 2f; val st = (bmp.height - vh) / 2f
        p.alpha = (255 * a).toInt().coerceIn(0, 255)
        c.drawBitmap(bmp, Rect(sl.toInt(), st.toInt(), (sl + vw).toInt().coerceAtMost(bmp.width), (st + vh).toInt().coerceAtMost(bmp.height)), RectF(0f, 0f, w, h), p)
        p.alpha = 255
    }

    private fun wrap(txt: String, size: Float, maxW: Float): List<String> {
        p.typeface = Ui.FONT_MED; p.textSize = size; p.letterSpacing = 0f
        val out = ArrayList<String>(); var cur = ""
        for (word in txt.split(" ")) {
            val t = if (cur.isEmpty()) word else "$cur $word"
            if (cur.isEmpty() || p.measureText(t) <= maxW) cur = t else { out.add(cur); cur = word }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    /** TWO-STEP AGE VERIFICATION panel: title bar, hazard stripe, SELECT YOUR AGE, the two rules, BELOW 18 / 18 OR ABOVE */
    private fun drawAge(c: Canvas, w: Float, h: Float, s: Float, tm: Long) {
        val k = if (step == OUT) 1f else ease((tm - stepT0) / 380f)
        val pw = 296f * s; val ph = 176f * s
        val cx = w / 2f; val cy = h / 2f + (1f - k) * 12f * s
        val r = RectF(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f)
        p.style = Paint.Style.FILL; p.shader = null
        p.color = ca(0x88000000.toInt(), k); c.drawRect(r.left + 3f * s, r.top + 5f * s, r.right + 3f * s, r.bottom + 5f * s, p)
        p.color = ca(0xF4141414.toInt(), k); c.drawRect(r, p)
        // title bar
        val hh = 24f * s
        p.shader = LinearGradient(0f, r.top, 0f, r.top + hh, ca(0xFFF6F6F6.toInt(), k), ca(0xFFC6CAD0.toInt(), k), Shader.TileMode.CLAMP)
        c.drawRect(r.left, r.top, r.right, r.top + hh, p); p.shader = null
        p.color = ca(0xFFADB2BA.toInt(), k)
        c.drawPath(Ui.polygon(r.right - 96f * s, r.top, r.right, r.top, r.right, r.top + hh, r.right - 110f * s, r.top + hh), p)
        p.typeface = Ui.FONT_BOLD; p.textSize = 10.5f * s; p.letterSpacing = 0.03f; p.textAlign = Paint.Align.LEFT; p.color = ca(0xFF191919.toInt(), k)
        c.drawText(AGE_TITLE, r.left + 12f * s, r.top + hh * 0.69f, p)
        p.letterSpacing = 0f
        // hazard stripe (gold / black) under the title bar
        val sy = r.top + hh; val sw = 7f * s; var sx = r.left; var odd = false
        while (sx < r.right) {
            p.color = ca(if (odd) 0xFF111111.toInt() else GOLD, k)
            c.drawRect(sx, sy, min(sx + sw, r.right), sy + 3f * s, p); sx += sw; odd = !odd
        }
        // texts
        val tx = r.left + 22f * s
        p.typeface = Ui.FONT_BOLD; p.textSize = 9.6f * s; p.letterSpacing = 0.03f; p.color = ca(GOLD, k)
        c.drawText(AGE_SELECT, tx, sy + 24f * s, p)
        p.letterSpacing = 0f
        var ty = sy + 42f * s
        val maxW = pw - 44f * s
        val lh = 11.4f * s
        for (para in AGE_TEXT) {
            val ls = wrap(para, 8.1f * s, maxW)
            p.typeface = Ui.FONT_MED; p.textSize = 8.1f * s; p.color = ca(0xFFD2D2D2.toInt(), k)
            for (ln in ls) { c.drawText(ln, tx, ty, p); ty += lh }
            ty += 5f * s
        }
        // buttons
        val bw = 108f * s; val bh = 28f * s; val gap = 20f * s
        val bx = cx - (2f * bw + gap) / 2f; val by = r.bottom - 16f * s - bh
        ageRects[0].set(bx, by, bx + bw, by + bh)
        ageRects[1].set(bx + bw + gap, by, bx + 2f * bw + gap, by + bh)
        goldButton(c, ageRects[0], "BELOW 18", s, k, pressed == 30 && step == AGE, false)
        goldButton(c, ageRects[1], "18 OR ABOVE", s, k, pressed == 31 && step == AGE, true)
        // frame
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * s; p.color = ca(0xFF3C3C3C.toInt(), k)
        c.drawRect(r, p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.LEFT
    }

    private fun drawIcon(c: Canvas, i: Int, cx: Float, cy: Float, r: Float, s: Float, a: Float) {
        val gold = LinearGradient(0f, cy - r, 0f, cy + r, 0xFFFFF0A0.toInt(), 0xFFFFB300.toInt(), Shader.TileMode.CLAMP)
        val dark = ca(0xFF1A0E00.toInt(), a)
        p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        when (i) {
            0 -> {   // parachute
                val canopy = RectF(cx - r, cy - r * 0.95f, cx + r, cy + r * 0.5f)
                val ay = (canopy.top + canopy.bottom) / 2f
                val px = cx; val py = cy + r * 0.78f
                p.style = Paint.Style.STROKE; p.shader = null; p.strokeWidth = 1.5f * s; p.color = ca(0xFFFFE9A0.toInt(), a)
                for (dx in floatArrayOf(-1f, -0.45f, 0.45f, 1f)) c.drawLine(cx + dx * r, ay, px, py, p)
                p.style = Paint.Style.FILL; p.shader = gold; p.alpha = (255 * a).toInt()
                c.drawArc(canopy, 180f, 180f, true, p); p.shader = null; p.alpha = 255
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * s; p.color = dark
                c.drawArc(canopy, 180f, 180f, true, p)
                c.drawLine(cx, canopy.top, cx - r * 0.45f, ay, p); c.drawLine(cx, canopy.top, cx + r * 0.45f, ay, p)
                p.style = Paint.Style.FILL; p.color = ca(0xFFFFF4C4.toInt(), a)
                c.drawCircle(px, py + r * 0.13f, r * 0.13f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f * s; c.drawLine(px, py + r * 0.26f, px, py + r * 0.62f, p)
            }
            1 -> {   // crosshair
                p.style = Paint.Style.STROKE; p.shader = null
                p.strokeWidth = 4.6f * s; p.color = dark
                c.drawCircle(cx, cy, r * 0.82f, p); c.drawCircle(cx, cy, r * 0.36f, p)
                p.strokeWidth = 2.2f * s; p.shader = gold; p.alpha = (255 * a).toInt()
                c.drawCircle(cx, cy, r * 0.82f, p); c.drawCircle(cx, cy, r * 0.36f, p)
                for (k in 0 until 4) {
                    val ang = k * Math.PI / 2
                    val ux = cos(ang).toFloat(); val uy = sin(ang).toFloat()
                    p.shader = null; p.strokeWidth = 4.6f * s; p.color = dark
                    c.drawLine(cx + ux * r * 0.52f, cy + uy * r * 0.52f, cx + ux * r * 1.12f, cy + uy * r * 1.12f, p)
                    p.shader = gold; p.alpha = (255 * a).toInt(); p.strokeWidth = 2.2f * s
                    c.drawLine(cx + ux * r * 0.52f, cy + uy * r * 0.52f, cx + ux * r * 1.12f, cy + uy * r * 1.12f, p)
                }
                p.shader = null; p.alpha = 255
                p.style = Paint.Style.FILL; p.color = ca(0xFFFF5A4A.toInt(), a); c.drawCircle(cx, cy, r * 0.10f, p)
            }
            else -> {   // veteran: gold shield + star
                Glow.badge(c, cx, cy, r * 2.15f, s)
                p.style = Paint.Style.FILL; p.shader = null; p.color = ca(0xFF4A2A00.toInt(), a)
                c.drawPath(star(cx, cy - r * 0.05f, r * 0.62f), p)
                p.color = ca(0xFFFFE680.toInt(), a)
                c.drawPath(star(cx, cy - r * 0.05f, r * 0.46f), p)
            }
        }
        p.shader = null; p.alpha = 255; p.style = Paint.Style.FILL
    }

    // ------------------------------------------------------------------ touch
    private fun hit(x: Float, y: Float): Int {
        if (step == NAME && goRect.contains(x, y)) return 1
        if (step == NAME && diceRect.contains(x, y)) return 3
        if (step == CLOSE) return 21
        if (step == AGE) { if (ageRects[0].contains(x, y)) return 30; if (ageRects[1].contains(x, y)) return 31; return 40 }
        if (step == PICK) {
            if (!startRect.isEmpty && startRect.contains(x, y)) return 2
            for (i in 0..2) if (cardRects[i].contains(x, y)) return 10 + i
        }
        if (step == ID) return 20
        return -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressed = hit(e.x, e.y); invalidate() }
            MotionEvent.ACTION_UP -> {
                val h = hit(e.x, e.y)
                val was = pressed; pressed = -1
                if (h == was) when {
                    h == 1 -> submitName()
                    h == 2 -> startClose()
                    h == 3 -> rollName()
                    h == 30 -> chooseAge(true)
                    h == 31 -> chooseAge(false)
                    h == 21 -> { if (now() - lineT0 > line.length * CHAR_MS) goAge(now()) }     // tap on the closing picture: continue as soon as the line is spoken
                    h in 10..12 -> { pick = h - 10; onSound?.invoke("tap") }
                    h == 20 -> { if (now() - lineT0 > line.length * CHAR_MS) goPick(now()) }   // tap on the ID card: continue as soon as the line is spoken
                    else -> { if (step == NAME) hideKeyboard() }                                 // tap on empty space: close the keyboard
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { pressed = -1; invalidate() }
        }
        return true
    }
}
