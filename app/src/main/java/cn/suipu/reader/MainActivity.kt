package cn.suipu.reader

import android.app.*
import android.media.ExifInterface
import android.net.Uri
import android.os.*
import android.content.*
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.*
import android.view.*
import android.widget.*
import org.json.*
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.*

data class Page(val file: String, var rotation: Int = 0, var left: Int = 0, var top: Int = 0, var right: Int = 0, var bottom: Int = 0)
data class Score(
    val id: String,
    var title: String,
    val pages: MutableList<Page> = mutableListOf(),
    var speed: Int = 12,
    var gap: Int = 8,
    var page: Int = 0,
    var fraction: Double = 0.0,
    var landscape: Boolean = true,
    var lastOpened: Long = 0L
)

class MainActivity : Activity() {
    private val scores = mutableListOf<Score>()
    private var current: Score? = null
    private var reader: ScoreView? = null
    private var screen = "home"
    private lateinit var root: LinearLayout
    private lateinit var play: Button
    private lateinit var status: TextView
    private var controls: LinearLayout? = null
    private var running = false
    private var counting = false
    private var busy = false
    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null
    private var lastFrame = 0L

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(time: Long) {
            if (!running) return
            val dt = if (lastFrame == 0L) 0.0 else min((time - lastFrame) / 1e9, 0.1)
            lastFrame = time
            val v = reader ?: return
            // 手指按住谱面时先不推进，松手后从这个位置接着滚，不需要重新按开始。
            if (v.touching) { Choreographer.getInstance().postFrameCallback(this); return }
            v.position = min(v.maximum(), v.position + dt * (current?.speed ?: 12) * resources.displayMetrics.density)
            v.invalidate()
            if (v.position >= v.maximum()) { pause(); status.text = "已到曲末" }
            else Choreographer.getInstance().postFrameCallback(this)
        }
    }

    @Suppress("DEPRECATION")
    private fun tintBars() {
        window.statusBarColor = Color.rgb(22, 55, 53)
        window.navigationBarColor = Color.rgb(22, 55, 53)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        tintBars()
        try {
            val file = File(filesDir, "library.json")
            if (file.exists()) {
                val a = JSONArray(file.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val s = Score(
                        o.getString("id"), o.getString("title"),
                        speed = o.optInt("speed", 12), gap = o.optInt("gap", 8),
                        page = o.optInt("page"), fraction = o.optDouble("fraction", 0.0),
                        landscape = o.optBoolean("landscape", true), lastOpened = o.optLong("lastOpened", 0L)
                    )
                    val pages = o.getJSONArray("pages")
                    for (j in 0 until pages.length()) {
                        val p = pages.getJSONObject(j)
                        s.pages.add(Page(p.getString("file"), p.optInt("rotation"), p.optInt("left"), p.optInt("top"), p.optInt("right"), p.optInt("bottom")))
                    }
                    scores.add(s)
                }
            }
        } catch (_: Exception) { toast("曲库读取失败，请保留应用数据并反馈问题") }
        home()
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun date(time: Long) = SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(time))

    private fun base(title: String) {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(6), dp(12), dp(6)); setBackgroundColor(Color.rgb(246, 246, 239)) }
        setContentView(root)
        root.addView(TextView(this).apply { text = title; textSize = 23f; setTextColor(Color.rgb(22, 70, 62)); setPadding(0, dp(6), 0, dp(8)) })
    }
    private fun button(text: String, action: () -> Unit) = Button(this).apply { this.text = text; isAllCaps = false; setOnClickListener { action() } }
    private fun row(parent: LinearLayout = root): LinearLayout = LinearLayout(this).also { parent.addView(it) }
    private fun addButton(r: LinearLayout, text: String, action: () -> Unit) { r.addView(button(text, action), LinearLayout.LayoutParams(0, -2, 1f)) }
    private fun info(text: String, parent: LinearLayout = root) { parent.addView(TextView(this).apply { this.text = text; textSize = 15f; setPadding(0, dp(8), 0, dp(8)) }) }

    private fun save() {
        val a = JSONArray()
        for (s in scores) {
            val p = JSONArray()
            s.pages.forEach { p.put(JSONObject().put("file", it.file).put("rotation", it.rotation).put("left", it.left).put("top", it.top).put("right", it.right).put("bottom", it.bottom)) }
            a.put(JSONObject().put("id", s.id).put("title", s.title).put("speed", s.speed).put("gap", s.gap).put("page", s.page).put("fraction", s.fraction).put("landscape", s.landscape).put("lastOpened", s.lastOpened).put("pages", p))
        }
        try {
            val atomic = android.util.AtomicFile(File(filesDir, "library.json"))
            val stream = atomic.startWrite()
            try { stream.write(a.toString().toByteArray()); atomic.finishWrite(stream) }
            catch (e: Exception) { atomic.failWrite(stream); throw e }
        } catch (_: Exception) { toast("保存失败，请检查手机剩余空间") }
    }
    private fun remember() { reader?.remember(); save() }

    private fun home() {
        pause(); reader?.release(); reader = null; current = null; screen = "home"
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        base("随谱 · 我的乐谱")
        info("让谱子慢慢走，让双手专心弹。\n离线使用 · 无需账号")
        root.addView(button("＋ 添加一首乐谱") {
            val input = EditText(this).apply { hint = "曲名，例如：程艾影"; setSingleLine() }
            AlertDialog.Builder(this).setTitle("新建乐谱").setView(input).setPositiveButton("从相册选择") { _, _ ->
                current = Score(UUID.randomUUID().toString(), input.text.toString().trim().ifEmpty { "未命名乐谱" })
                scores.add(current!!); save(); pickGallery()
            }.setNegativeButton("取消", null).show()
        })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        if (scores.isEmpty()) info("还没有乐谱。先从相册添加照片，再调整页序。", list)
        scores.forEach { s -> scoreRow(list, s) }
    }

    private fun scoreRow(list: LinearLayout, s: Score) {
        val card = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
        val thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(Color.rgb(226, 226, 216))
            s.pages.firstOrNull()?.let { first -> decode(first, dp(64).coerceAtLeast(96))?.let { setImageBitmap(it) } }
        }
        card.addView(thumb, LinearLayout.LayoutParams(dp(48), dp(64)))
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        column.addView(TextView(this).apply { text = s.title; textSize = 18f; setTextColor(Color.rgb(22, 70, 62)) })
        val meta = "${s.pages.size} 页" + if (s.lastOpened > 0) " · 上次 ${date(s.lastOpened)}" else ""
        column.addView(TextView(this).apply { text = meta; textSize = 13f; setTextColor(Color.rgb(110, 110, 100)) })
        card.addView(column, LinearLayout.LayoutParams(0, -1, 1f))
        card.setOnClickListener { current = s; if (s.pages.isEmpty()) editor() else reading() }
        list.addView(card)
        val r = row(list)
        addButton(r, "整理") { current = s; editor() }
        addButton(r, "重命名") {
            val input = EditText(this).apply { setText(s.title) }
            AlertDialog.Builder(this).setTitle("重命名").setView(input).setPositiveButton("保存") { _, _ -> s.title = input.text.toString().trim().ifEmpty { s.title }; save(); home() }.setNegativeButton("取消", null).show()
        }
        addButton(r, "删除") {
            AlertDialog.Builder(this).setMessage("删除《${s.title}》及应用内照片？手机相册原图不会删除。").setPositiveButton("删除") { _, _ ->
                s.pages.forEach { File(filesDir, it.file).delete() }; scores.remove(s); save(); home()
            }.setNegativeButton("取消", null).show()
        }
    }

    /** 从系统相册（图库）多选照片；机型没有相册选择器时再退回文件选择器。 */
    private fun pickGallery() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        try { startActivityForResult(intent, 10) }
        catch (_: ActivityNotFoundException) { toast("没有找到相册选择器，改用文件选择"); pickFiles() }
        catch (_: Exception) { toast("无法打开相册选择器"); editor() }
    }

    /** 从文件管理里选图片，相册里找不到的照片（如导出的截图）走这里。 */
    private fun pickFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true) }
        try { startActivityForResult(intent, 10) } catch (_: Exception) { toast("无法打开文件选择器"); editor() }
    }

    @Deprecated("System picker compatibility")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (request != 10) return
        val s = current ?: return
        if (result != RESULT_OK || data == null) {
            // 新建后又在选照片时取消，不要留下空曲目。
            if (s.pages.isEmpty()) { scores.remove(s); save(); home() } else editor()
            return
        }
        val uris = data.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data.data)
        busy = true; base("正在导入照片…"); info("正在复制到本地曲库，请稍候。\n照片会按拍摄方向摆正并压缩，手机相册里的原图不受影响。")
        Thread {
            val added = mutableListOf<Page>(); var failed = 0
            uris.forEach { uri ->
                val page = importPage(uri)
                if (page == null) failed++ else added.add(page)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                s.pages.addAll(added); busy = false; save(); editor()
                if (failed > 0) toast("${added.size} 张导入成功，$failed 张无法读取")
            }
        }.start()
    }

    /** 复制一张照片到私有目录：按 EXIF 摆正、限制长边 2400px、转为 JPEG，之后的显示不再依赖原始 EXIF。 */
    private fun importPage(uri: Uri): Page? {
        val name = "${UUID.randomUUID()}.jpg"
        val target = File(filesDir, name)
        val temp = File(filesDir, "$name.tmp")
        try {
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input)
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            val orientation = try {
                FileInputStream(temp).use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            } catch (_: Exception) { ExifInterface.ORIENTATION_NORMAL }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
            val source = BitmapFactory.decodeFile(temp.path, BitmapFactory.Options().apply { inSampleSize = sample })
            requireNotNull(source)
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> { postRotate(180f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(-90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(-90f)
                }
            }
            val upright = if (orientation == ExifInterface.ORIENTATION_NORMAL) source
            else Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).also { if (it !== source) source.recycle() }
            // JPEG 没有透明通道，带透明的截图要先垫白底，否则透明区域会变黑。
            val opaque = if (upright.hasAlpha()) {
                Bitmap.createBitmap(upright.width, upright.height, Bitmap.Config.ARGB_8888).also { background ->
                    Canvas(background).apply { drawColor(Color.WHITE); drawBitmap(upright, 0f, 0f, null) }
                    upright.recycle()
                }
            } else upright
            target.outputStream().use { out -> require(opaque.compress(Bitmap.CompressFormat.JPEG, 92, out)) }
            opaque.recycle()
            require(target.length() > 0)
            return Page(name)
        } catch (_: Exception) {
            target.delete(); return null
        } catch (_: OutOfMemoryError) {
            target.delete(); return null
        } finally {
            temp.delete()
        }
    }

    private fun editor() {
        pause(); reader?.release(); reader = null; screen = "edit"
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val s = current ?: return home()
        base("整理 · ${s.title}")
        val r = row(); addButton(r, "返回曲库") { save(); home() }; addButton(r, "相册添加") { pickGallery() }; addButton(r, "文件添加") { pickFiles() }; addButton(r, "开始看谱") { if (s.pages.isNotEmpty()) reading() else toast("请先添加照片") }
        info("按上移／下移调整页序；横倒照片先旋转。裁边以旋转后的方向为准。")
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        s.pages.forEachIndexed { index, p ->
            info("第 ${index + 1} 页 · 旋转 ${p.rotation}°", list)
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(decode(p, dp(120).coerceAtLeast(220))) }
            list.addView(image, LinearLayout.LayoutParams(-1, dp(170)))
            val buttons = row(list)
            addButton(buttons, "↑") { if (index > 0) { Collections.swap(s.pages, index, index - 1); s.page = 0; s.fraction = 0.0; save(); editor() } }
            addButton(buttons, "↓") { if (index < s.pages.lastIndex) { Collections.swap(s.pages, index, index + 1); s.page = 0; s.fraction = 0.0; save(); editor() } }
            addButton(buttons, "左转") { rotate(p, -90); save(); editor() }
            addButton(buttons, "右转") { rotate(p, 90); save(); editor() }
            addButton(buttons, "裁边") { crop(p) }
            addButton(buttons, "删除") { AlertDialog.Builder(this).setMessage("删除第 ${index + 1} 页？").setPositiveButton("删除") { _, _ -> s.pages.remove(p); File(filesDir, p.file).delete(); s.page = 0; s.fraction = 0.0; save(); editor() }.setNegativeButton("取消", null).show() }
        }
    }

    private fun rotate(p: Page, delta: Int) {
        p.rotation = ((p.rotation + delta) % 360 + 360) % 360
        p.left = 0; p.right = 0; p.top = 0; p.bottom = 0
    }

    private fun crop(p: Page) {
        val original = intArrayOf(p.left, p.top, p.right, p.bottom)
        val values = original.copyOf()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(12), 0) }
        val preview = CropPreview(decode(p, dp(180).coerceAtLeast(320), crop = false), values)
        layout.addView(preview, LinearLayout.LayoutParams(-1, dp(200)))
        listOf("左", "上", "右", "下").forEachIndexed { i, label ->
            val text = TextView(this).apply { this.text = "$label：${values[i]}%" }
            layout.addView(text)
            layout.addView(SeekBar(this).apply {
                max = 35; progress = values[i]
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                        values[i] = value; text.text = "$label：$value%"; preview.invalidate()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onStopTrackingTouch(bar: SeekBar) {}
                })
            })
        }
        var accepted = false
        val dialog = AlertDialog.Builder(this).setTitle("裁掉白边（保留原图）").setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton("保存") { _, _ -> accepted = true; p.left = values[0]; p.top = values[1]; p.right = values[2]; p.bottom = values[3]; save(); editor() }
            .setNegativeButton("取消", null).setNeutralButton("清除裁剪") { _, _ -> accepted = true; p.left = 0; p.top = 0; p.right = 0; p.bottom = 0; save(); editor() }.create()
        dialog.setOnDismissListener { if (!accepted && !isFinishing) { p.left = original[0]; p.top = original[1]; p.right = original[2]; p.bottom = original[3] } }
        dialog.show()
    }

    /** 旋转（并按需裁边）后的位图；targetWidth 是解码后的像素宽度上限，crop = false 时只旋转不裁。 */
    private fun decode(p: Page, targetWidth: Int, crop: Boolean = true): Bitmap? {
        try {
            val file = File(filesDir, p.file)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0) return null
            val turned = p.rotation % 180 != 0
            val sourceWidth = if (turned) bounds.outHeight else bounds.outWidth
            var sample = 1
            while (sourceWidth.toDouble() / sample > max(targetWidth, 96) * 1.25) sample *= 2
            val source = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
            val rotated = if (p.rotation == 0) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(p.rotation.toFloat()) }, true).also { if (it !== source) source.recycle() }
            if (!crop) return rotated
            val x = rotated.width * p.left / 100; val y = rotated.height * p.top / 100
            val w = max(1, rotated.width * (100 - p.left - p.right) / 100); val h = max(1, rotated.height * (100 - p.top - p.bottom) / 100)
            return Bitmap.createBitmap(rotated, x, y, min(w, rotated.width - x), min(h, rotated.height - y)).also { if (it !== rotated) rotated.recycle() }
        } catch (_: Exception) { return null } catch (_: OutOfMemoryError) { return null }
    }

    private fun reading() {
        val s = current ?: return
        pause(); reader?.release(); reader = null
        screen = "read"; s.lastOpened = System.currentTimeMillis(); save()
        base(s.title)
        status = root.getChildAt(0) as TextView
        status.textSize = 16f; status.text = "轻点暂停 · 拖动微调位置 · ${s.pages.size} 页"
        requestedOrientation = if (s.landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val v = ScoreView(s); reader = v
        root.addView(v, LinearLayout.LayoutParams(-1, 0, 1f))
        controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; root.addView(controls)
        val speedRow = row(controls!!)
        val speedLabel = TextView(this).apply { text = "速度 ${s.speed}"; gravity = Gravity.CENTER_VERTICAL }
        speedRow.addView(speedLabel)
        speedRow.addView(SeekBar(this).apply {
            max = 79; progress = s.speed - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, value: Int, user: Boolean) { s.speed = value + 1; speedLabel.text = "速度 ${s.speed}" }
                override fun onStartTrackingTouch(b: SeekBar) {}
                override fun onStopTrackingTouch(b: SeekBar) { save() }
            })
        }, LinearLayout.LayoutParams(0, dp(40), 1f))
        val gapRow = row(controls!!)
        val gapLabel = TextView(this).apply { text = "页距 ${s.gap}"; gravity = Gravity.CENTER_VERTICAL }
        gapRow.addView(gapLabel)
        gapRow.addView(SeekBar(this).apply {
            max = 60; progress = s.gap
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, value: Int, user: Boolean) { s.gap = value; gapLabel.text = "页距 $value"; v.gapChanged() }
                override fun onStartTrackingTouch(b: SeekBar) {}
                override fun onStopTrackingTouch(b: SeekBar) { save() }
            })
        }, LinearLayout.LayoutParams(0, dp(40), 1f))
        val r = row(controls!!)
        play = button("开始") { if (running || counting) pause() else countdown() }; r.addView(play, LinearLayout.LayoutParams(0, -2, 1f))
        addButton(r, "从头") { pause(); v.position = 0.0; v.invalidate(); remember() }
        addButton(r, if (s.landscape) "竖屏" else "横屏") {
            pause(); s.landscape = !s.landscape; save()
            requestedOrientation = if (s.landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        addButton(r, "隐藏") { controls?.visibility = View.GONE }
        addButton(r, "整理") { remember(); editor() }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun countdown() {
        if ((reader?.maximum() ?: 0.0) <= 0.0) { toast("当前谱面无需滚动，或尚未完成布局"); return }
        if (reader!!.position >= reader!!.maximum()) { toast("已到曲末，请先回到要练习的位置"); return }
        counting = true; play.text = "取消"; var remaining = 5
        tick = object : Runnable { override fun run() {
            if (!counting) return
            if (remaining > 0) { status.text = "$remaining 秒后开始…"; remaining--; handler.postDelayed(this, 1000) }
            else { counting = false; running = true; lastFrame = 0; play.text = "暂停"; status.text = "正在滚动 · 轻点暂停 · 拖动微调"; controls?.visibility = View.GONE; Choreographer.getInstance().postFrameCallback(frame) }
        } }; handler.post(tick!!)
    }

    private fun pause() {
        running = false; counting = false; lastFrame = 0
        reader?.touching = false
        tick?.let { handler.removeCallbacks(it) }; Choreographer.getInstance().removeFrameCallback(frame)
        if (::play.isInitialized) play.text = "开始"
        if (::status.isInitialized && screen == "read") status.text = "已暂停 · 拖动回看"
        if (screen != "read") window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onPause() { super.onPause(); pause(); remember(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    override fun onResume() { super.onResume(); if (screen == "read") window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    override fun onConfigurationChanged(config: Configuration) { reader?.remember(); super.onConfigurationChanged(config); pause(); reader?.restoreOnLayout() }
    @Deprecated("Legacy back support")
    override fun onBackPressed() { if (busy) { toast("正在导入，请稍候"); return }; if (screen != "home") { remember(); home() } else super.onBackPressed() }
    override fun onDestroy() { pause(); reader?.release(); super.onDestroy() }

    /** 裁边对话框的预览：只解码一次，拖动滑块时只重画遮罩。 */
    private inner class CropPreview(private val bitmap: Bitmap?, private val values: IntArray) : View(this@MainActivity) {
        private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val scrim = Paint().apply { color = 0x99000000.toInt() }
        private val framePaint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = dp(2).toFloat(); color = Color.WHITE }
        private val box = RectF()
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val b = bitmap ?: return
            val scale = min(width.toFloat() / b.width, height.toFloat() / b.height)
            val w = b.width * scale; val h = b.height * scale
            val left = (width - w) / 2f; val top = (height - h) / 2f
            box.set(left, top, left + w, top + h); canvas.drawBitmap(b, null, box, imagePaint)
            val l = left + w * values[0] / 100f; val t = top + h * values[1] / 100f
            val r = left + w - w * values[2] / 100f; val d = top + h - h * values[3] / 100f
            canvas.drawRect(left, top, left + w, t, scrim)
            canvas.drawRect(left, d, left + w, top + h, scrim)
            canvas.drawRect(left, t, l, d, scrim)
            canvas.drawRect(r, t, left + w, d, scrim)
            box.set(l, t, r, d); canvas.drawRect(box, framePaint)
        }
    }

    inner class ScoreView(private val score: Score) : View(this@MainActivity) {
        var position = 0.0
        private var offsets = DoubleArray(0)
        private var heights = DoubleArray(0)
        private var aspects = DoubleArray(0)
        private var total = 0.0
        private var restore = true
        private var downY = 0f
        private var downAt = 0f
        private var moved = false
        var touching = false
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val box = RectF()
        private val cache = object : android.util.LruCache<Int, Bitmap>(40 * 1024 * 1024) {
            override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
        }
        private val loading = Collections.synchronizedSet(HashSet<Int>())
        private val failed = Collections.synchronizedSet(HashSet<Int>())
        init { setBackgroundColor(Color.WHITE); contentDescription = "乐谱，轻触暂停，拖动上下移动" }

        fun release() { cache.evictAll() }
        fun maximum() = max(0.0, total - height)
        fun restoreOnLayout() { restore = true; requestLayout(); invalidate() }

        /** 在本页和下一页进入视野前先把位图解码好，避免翻到下一页时卡一下。 */
        private fun prefetch() {
            if (offsets.isEmpty() || width <= 0) return
            val from = position - height
            val to = position + height * 2
            val target = min(width, 2200).coerceAtLeast(600)
            score.pages.forEachIndexed { i, p ->
                if (i >= offsets.size) return@forEachIndexed
                if (offsets[i] > to || offsets[i] + heights[i] < from) return@forEachIndexed
                if (cache.get(i) != null || failed.contains(i) || !loading.add(i)) return@forEachIndexed
                Thread {
                    val bitmap = decode(p, target)
                    loading.remove(i)
                    if (bitmap == null) failed.add(i) else cache.put(i, bitmap)
                    postInvalidateOnAnimation()
                }.start()
            }
        }

        private fun anchor(): Pair<Int, Double> {
            if (offsets.isEmpty()) return 0 to 0.0
            val i = offsets.indexOfLast { it <= position }.coerceIn(0, offsets.lastIndex)
            val fraction = if (heights[i] <= 0.0) 0.0 else ((position - offsets[i]) / heights[i]).coerceIn(0.0, 1.0)
            return i to fraction
        }

        fun remember() {
            if (offsets.isEmpty()) return
            val (i, fraction) = anchor()
            score.page = i; score.fraction = fraction
        }

        /** 页间空白改变时只重算纵向位置，不重新解码。 */
        fun gapChanged() {
            if (width <= 0 || aspects.isEmpty()) return
            val (i, fraction) = anchor()
            layoutOffsets(width)
            position = (offsets[i] + heights[i] * fraction).coerceIn(0.0, maximum())
            invalidate()
        }

        private fun measurePages() {
            aspects = DoubleArray(score.pages.size)
            score.pages.forEachIndexed { i, p ->
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(File(filesDir, p.file).path, o)
                val turned = p.rotation % 180 != 0
                val width = max(1, if (turned) o.outHeight else o.outWidth) * (100 - p.left - p.right) / 100.0
                val height = max(1, if (turned) o.outWidth else o.outHeight) * (100 - p.top - p.bottom) / 100.0
                aspects[i] = if (width <= 0.0) 1.0 else height / width
            }
        }

        private fun layoutOffsets(w: Int) {
            offsets = DoubleArray(score.pages.size); heights = DoubleArray(score.pages.size); total = 0.0
            val gap = dp(score.gap).toDouble()
            score.pages.forEachIndexed { i, _ ->
                offsets[i] = total; heights[i] = w * aspects[i]; total += heights[i] + gap
            }
            if (score.pages.isNotEmpty()) total = max(0.0, total - gap)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w <= 0) return
            if (aspects.size != score.pages.size) measurePages()
            layoutOffsets(w)
            if (restore || w != oldw) {
                val i = score.page.coerceIn(0, max(0, score.pages.lastIndex))
                position = if (offsets.isEmpty()) 0.0 else offsets[i] + heights[i] * score.fraction
                restore = false
            }
            position = position.coerceIn(0.0, maximum())
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            prefetch()
            score.pages.forEachIndexed { i, p ->
                if (i >= offsets.size) return@forEachIndexed
                val y = (offsets[i] - position).toFloat(); val h = heights[i].toFloat()
                if (y > height || y + h < 0) return@forEachIndexed
                var bitmap = cache.get(i)
                if (bitmap == null && !failed.contains(i)) {
                    bitmap = decode(p, min(width, 2200).coerceAtLeast(600))
                    if (bitmap == null) failed.add(i) else cache.put(i, bitmap)
                }
                if (bitmap != null) { box.set(0f, y, width.toFloat(), y + h); canvas.drawBitmap(bitmap, null, box, paint) }
                else {
                    paint.color = Color.DKGRAY; paint.textSize = dp(18).toFloat()
                    canvas.drawText("第 ${i + 1} 页无法显示，请重新导入", dp(12).toFloat(), max(dp(32).toFloat(), y + dp(32)), paint)
                }
            }
        }

        override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downAt = event.y; downY = event.y; moved = false
                    // 已经暂停时，按一下就把控制栏调出来；滚动中或倒计时中则等松手再判断是“轻点”还是“拖动”。
                    if (!running && !counting) { pause(); controls?.visibility = View.VISIBLE }
                    touching = true
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!moved && abs(event.y - downAt) > slop) { moved = true; downY = event.y }
                    if (moved) {
                        position = (position + downY - event.y).coerceIn(0.0, maximum()); downY = event.y; invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    touching = false
                    // 拖动只是微调位置，滚动继续；轻点才是暂停。
                    if (!moved) { pause(); controls?.visibility = View.VISIBLE }
                    performClick(); remember(); return true
                }
                MotionEvent.ACTION_CANCEL -> { touching = false; remember(); return true }
            }
            return true
        }
        override fun performClick(): Boolean { super.performClick(); return true }
    }
}
