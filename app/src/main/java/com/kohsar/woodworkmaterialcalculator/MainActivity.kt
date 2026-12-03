package com.kohsar.woodworkmaterialcalculator

import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.max

data class CutPiece(
    val name: String,
    val width: Double,
    val height: Double,
    val quantity: Int,
    val material: String = "Lamination"
)

data class PlacedPiece(
    val name: String,
    val width: Double,
    val height: Double,
    val x: Double,
    val y: Double,
    val rotated: Boolean
)

data class Remnant(val width: Double, val height: Double, val x: Double, val y: Double)

data class SheetLayout(
    val pieces: MutableList<PlacedPiece>,
    val usedWidth: Double,
    val usedHeight: Double,
    val leftovers: List<Remnant>,
    val usedStoredRemnant: Boolean
)

data class MaterialLine(
    val name: String,
    var quantity: Double,
    val unit: String,
    val note: String = ""
)

class MainActivity : AppCompatActivity() {

    private val sheetWidth = 48.0
    private val sheetHeight = 96.0
    private var kerf = 0.125
    // Preview calculations never change inventory. These are committed only when the user finishes the project.
    private val pendingOffcuts = linkedMapOf<String, String>()

    private val ratePrefs by lazy {
        getSharedPreferences("material_rates", MODE_PRIVATE)
    }

    // Reference-only market rates. These are NEVER added to the final material bill.
    // Values can be changed by the user and are saved offline on the phone.
    private val defaultRates = linkedMapOf(
        "UV Sheet" to 3200.0,
        "Lasani Sheet" to 4800.0,
        "Press Sheet" to 0.0,
        "Lamination Sheet" to 3200.0,
        "Lakar / Timber" to 67.0,
        "PVC Edge Tape" to 0.0,
        "Gola / Aluminium Profile" to 0.0,
        "L- Patti / کونی" to 0.0,
        "PVC Panel" to 0.0,
        "Wallpaper" to 0.0,
        "Silicone" to 0.0,
        "Glue / Gilue" to 0.0,
        "Samad Bond" to 0.0,
        "Elfy" to 0.0,
        "Jimsa" to 0.0,
        "Hanger Pipe" to 0.0,
        "Bracket" to 0.0,
        "Kitchen Leg / Paye" to 0.0,
        "2-inch Steel Keel" to 0.0,
        "Steel Nail / Keel" to 0.0,
        "T-Keel / Headless Nail" to 0.0,
        "1/2-inch Screw" to 0.0,
        "3/4-inch Screw" to 0.0,
        "1-inch Screw" to 0.0,
        "1-1/2-inch Screw" to 0.0,
        "1-1/2 Black Screw" to 0.0,
        "2-inch Screw" to 0.0,
        "2-1/2-inch Screw" to 0.0,
        "3/4 #6 Screw" to 0.0,
        "3/4 #4 Screw" to 0.0,
        "1/2 #4 Screw" to 0.0,
        "3/4 #17 Nail" to 0.0,
        "3/4 #20 Nail" to 0.0,
        "1-1/2 #17 Nail" to 0.0,
        "Door Hinge / Qabza" to 0.0,
        "Kitchen Hinge" to 0.0,
        "Lift-Up / Gas Stay Mechanism" to 0.0,
        "Drawer Channel 10-inch" to 0.0,
        "Drawer Channel 12-inch" to 0.0,
        "Drawer Channel 14-inch" to 0.0,
        "Drawer Channel 16-inch" to 0.0,
        "Drawer Channel 18-inch" to 0.0,
        "Drawer Lock" to 0.0,
        "Door Lock" to 0.0,
        "Door Catcher / کیچر" to 0.0,
        "Magnet" to 0.0,
        "Handle" to 0.0,
        "Chadar Handle" to 0.0,
        "Screw Packet / Dabi" to 0.0
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float = 16f): TextView =
        TextView(this).apply {
            this.text = value
            textSize = size
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

    private fun field(hint: String): EditText =
        EditText(this).apply {
            this.hint = hint
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

    private fun button(label: String): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
        }

    private fun showHome() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(root)

        root.addView(text("Woodwork Material Calculator", 25f))
        root.addView(text("Offline • Sheet stock 48 × 96 inches", 16f))
        root.addView(text("اصل cutting calculation: piece size + quantity + rotation + kerf", 14f))
        val sketchButton = button("Read Almari Sketch / خاکے کی تصویر پڑھیں")
        root.addView(sketchButton)
        sketchButton.setOnClickListener {            startActivityForResult(android.content.Intent(this, SketchReaderActivity::class.java), 4110)
        }

        root.addView(text("Default material for new pieces / نئے پیس کا مٹیریل", 16f))
        val material = Spinner(this).apply {            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Lamination", "Lasani", "UV", "Press")
            )
        }
        root.addView(material)

        root.addView(text("Current estimated rates (not included in bill)", 17f))
        root.addView(text("یہ صرف اندازاً rate ہے۔ Bill میں rate/amount شامل نہیں ہوگا۔", 13f))

        val rateInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(rateInfo)

        fun currentRate(name: String): Double =
            ratePrefs.getFloat(name, defaultRates[name]!!.toFloat()).toDouble()

        fun refreshRateInfo() {
            rateInfo.removeAllViews()
            defaultRates.keys.forEach { name ->
                val unit = rateUnit(name)
                rateInfo.addView(
                    text(name + ": " + format(currentRate(name)) + " PKR " + unit, 14f)
                )
            }
        }

        refreshRateInfo()

        val editRates = button("Edit / Update Rates")
        root.addView(editRates)
        editRates.setOnClickListener {
            showRateEditor()
        }

        val historyButton = button("Saved Projects / محفوظہ پروجیکٹس")
        root.addView(historyButton)
        historyButton.setOnClickListener { showProjectHistory() }

        val backupButton = button("Backup / Restore Data")
        root.addView(backupButton)
        backupButton.setOnClickListener { showBackupRestoreOptions() }

        root.addView(text("Work / Item — select all that apply", 16f))
        val workOptions = linkedMapOf<String, CheckBox>()
        listOf("Dressing Almari", "Kitchen Almari", "Room Door", "Custom Work").forEach { option ->
            val check = CheckBox(this).apply {
                text = option
                isChecked = option == "Dressing Almari"
            }
            workOptions[option] = check
            root.addView(check)
        }

        root.addView(text("Automatic hardware rules / خودکار hardware calculation", 18f))
        root.addView(text("صرف وہ rules شامل ہیں جو آپ کے workshop rules میں واضح ہیں؛ باقی items بعد میں editable ہوں گے۔", 13f))

        val doorHeight = field("Door height (inch)")
        val doorHeightRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        doorHeightRow.addView(text("Room Door Height", 15f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        doorHeightRow.addView(doorHeight, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(doorHeightRow)

        val drawerCount = field("Drawer quantity")
        val drawerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        drawerRow.addView(text("Drawers", 15f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        drawerRow.addView(drawerCount, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(drawerRow)

        val kitchenDoorCount = field("Kitchen side-opening doors")
        val upwardDoorCount = field("Upward-opening doors")
        val kitchenHingeCount = field("Kitchen hinge quantity")
        val roomDoorHingeOverride = field("Manual room-door hinge count (optional)")
        fun addCountField(label: String, input: EditText) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(text(label, 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(row)
        }
        addCountField("Kitchen doors", kitchenDoorCount)
        addCountField("Upward doors", upwardDoorCount)
        addCountField("Kitchen hinges (actual count)", kitchenHingeCount)
        addCountField("Room-door hinges (manual override)", roomDoorHingeOverride)

        root.addView(text("Drawer channel size", 14f))
        val channelSize = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("10", "12", "14", "16", "18")
            )
        }
        root.addView(channelSize)

        root.addView(text("Add required cutting pieces", 18f))
        val pieceContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(pieceContainer)

        fun addPieceRow() {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val name = EditText(this).apply {
                hint = "Piece name"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f)
            }
            val width = field("W").apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val height = field("H").apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val qty = field("Qty").apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val pieceMaterial = Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    listOf("Lamination", "Lasani", "UV", "Press")
                )
                setSelection(listOf("Lamination", "Lasani", "UV", "Press").indexOf(material.selectedItem.toString()).coerceAtLeast(0))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            row.addView(name)
            row.addView(width)
            row.addView(height)
            row.addView(qty)
            row.addView(pieceMaterial)
            pieceContainer.addView(row)
        }

        addPieceRow()
        addPieceRow()
        val sketchJson = ratePrefs.getString("pending_sketch_pieces", null)
        if (!sketchJson.isNullOrBlank()) {
            try {
                val sketchArray = org.json.JSONArray(sketchJson)
                while (pieceContainer.childCount < sketchArray.length()) addPieceRow()
                for (i in 0 until sketchArray.length()) {
                    val item = sketchArray.getJSONObject(i)
                    val row = pieceContainer.getChildAt(i) as LinearLayout
                    (row.getChildAt(0) as EditText).setText(item.optString("name"))
                    (row.getChildAt(1) as EditText).setText(item.optString("width"))
                    (row.getChildAt(2) as EditText).setText(item.optString("height"))
                    (row.getChildAt(3) as EditText).setText(item.optString("quantity", "1"))
                    val mat = item.optString("material", "Lamination")
                    (row.getChildAt(4) as Spinner).setSelection(listOf("Lamination", "Lasani", "UV", "Press").indexOf(mat).coerceAtLeast(0))
                }
                ratePrefs.edit().remove("pending_sketch_pieces").apply()
                Toast.makeText(this, "Sketch pieces loaded. Verify every size.", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Could not load sketch pieces; enter them manually.", Toast.LENGTH_LONG).show()
            }
        }

        val addRow = button("+ Add Piece")
        root.addView(addRow)
        addRow.setOnClickListener { addPieceRow() }
        root.addView(text("Kerf / blade cut (inch)", 16f))
        val kerfField = field("Example: 0.125")
        kerfField.setText("0.125")
        root.addView(kerfField)

        val calculate = button("Calculate 48 × 96 Cutting")
        root.addView(calculate)

        calculate.setOnClickListener {
            val pieces = mutableListOf<CutPiece>()

            for (i in 0 until pieceContainer.childCount) {
                val row = pieceContainer.getChildAt(i) as LinearLayout
                val name = (row.getChildAt(0) as EditText).text.toString().trim()
                val widthText = (row.getChildAt(1) as EditText).text.toString().trim()
                val heightText = (row.getChildAt(2) as EditText).text.toString().trim()
                val qtyText = (row.getChildAt(3) as EditText).text.toString().trim()

                // Completely empty rows are optional; partially filled rows are errors.
                if (name.isEmpty() && widthText.isEmpty() && heightText.isEmpty() && qtyText.isEmpty()) {
                    continue
                }
                val width = widthText.toDoubleOrNull()
                val height = heightText.toDoubleOrNull()
                val qty = qtyText.toIntOrNull()
                if (name.isEmpty() || width == null || height == null || qty == null) {
                    Toast.makeText(this, "Piece ${i + 1}: نام، چوڑائی، لمبائی اور quantity مکمل درج کریں", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                if (!width.isFinite() || !height.isFinite() || width <= 0.0 || height <= 0.0 || qty <= 0) {
                    Toast.makeText(this, "Piece ${i + 1}: سائز اور quantity صفر سے زیادہ ہونی چاہیے", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val fitsStock = (width <= sheetWidth && height <= sheetHeight) ||
                        (height <= sheetWidth && width <= sheetHeight)
                if (!fitsStock) {
                    Toast.makeText(this, "Piece ${i + 1}: ${width} × ${height} inch، 48 × 96 sheet میں نہیں آ سکتا", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val pieceMaterial = (row.getChildAt(4) as Spinner).selectedItem.toString()
                pieces.add(CutPiece(name, width, height, qty, pieceMaterial))
            }

            val kText = kerfField.text.toString().trim()
            val k = kText.toDoubleOrNull()
            if (k == null || !k.isFinite() || k < 0.0 || k >= minOf(sheetWidth, sheetHeight)) {
                Toast.makeText(this, "Kerf درست درج کریں؛ منفی یا بہت بڑا سائز درست نہیں", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            kerf = k

            if (pieces.isEmpty()) {
                Toast.makeText(this, "کم از کم ایک مکمل piece درج کریں", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedWorks = workOptions.filterValues { it.isChecked }.keys.toList()
            if (selectedWorks.isEmpty()) {
                Toast.makeText(this, "کم از کم ایک Work منتخب کریں", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val doorHeightText = doorHeight.text.toString().trim()
            val drawerCountText = drawerCount.text.toString().trim()
            val kitchenDoorCountText = kitchenDoorCount.text.toString().trim()
            val upwardDoorCountText = upwardDoorCount.text.toString().trim()
            val kitchenHingeCountText = kitchenHingeCount.text.toString().trim()
            val roomDoorHingeOverrideText = roomDoorHingeOverride.text.toString().trim()

            val doorHeightValue = doorHeightText.takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            val drawerCountValue = drawerCountText.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val kitchenDoorCountValue = kitchenDoorCountText.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val upwardDoorCountValue = upwardDoorCountText.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val kitchenHingeCountValue = kitchenHingeCountText.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val roomDoorHingeOverrideValue = roomDoorHingeOverrideText.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val channelSizeValue = channelSize.selectedItem.toString().toIntOrNull()

            if (doorHeightText.isNotEmpty() &&
                (doorHeightValue == null || !doorHeightValue.isFinite() || doorHeightValue <= 0.0)
            ) {
                Toast.makeText(this, "Room Door height درست درج کریں؛ صفر یا منفی سائز قبول نہیں", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val countInputs = listOf(
                "Drawers" to (drawerCountText to drawerCountValue),
                "Kitchen doors" to (kitchenDoorCountText to kitchenDoorCountValue),
                "Upward doors" to (upwardDoorCountText to upwardDoorCountValue),
                "Kitchen hinges" to (kitchenHingeCountText to kitchenHingeCountValue),
                "Room-door hinges" to (roomDoorHingeOverrideText to roomDoorHingeOverrideValue)
            )
            val invalidCount = countInputs.firstOrNull { (_, input) ->
                input.first.isNotEmpty() && (input.second?.let { it < 0 } ?: true)
            }
            if (invalidCount != null) {
                Toast.makeText(this, "${invalidCount.first}: quantity صفر یا مثبت مکمل عدد ہونی چاہیے", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val rawMaterials = selectedWorks.flatMap { selectedWork ->
                calculateWorkshopMaterials(
                    selectedWork, doorHeightValue, drawerCountValue,
                    kitchenDoorCountValue, upwardDoorCountValue,
                    kitchenHingeCountValue, channelSizeValue, roomDoorHingeOverrideValue
                )
            }.toMutableList()

            if ((drawerCountValue ?: 0) > 0) {
                val drawers = drawerCountValue!!.toDouble()
                rawMaterials.add(MaterialLine("Chadar Handle", drawers * 2.0, "pcs", "2 handles per drawer"))
            }

            // Aggregate all hardware/material lines together so the same item is never shown twice.
            val combinedMaterials = rawMaterials.groupBy { Pair(it.name, it.unit) }.values.map { sameItems ->
                val first = sameItems.first()
                first.copy(
                    quantity = sameItems.sumOf { it.quantity },
                    note = sameItems.map { it.note }.filter { it.isNotBlank() }.distinct().joinToString("; ")
                )
            }.toMutableList()

            showCuttingResult(selectedWorks.joinToString(" + "), pieces, combinedMaterials)
        }

        root.addView(text("مثال: 18 × 96 کے 2 pieces ایک 48 × 96 sheet میں آ سکتے ہیں؛ بچا ہوا حصہ بھی result میں دکھایا جائے گا۔", 13f))
        setContentView(scroll)    }

    private fun rateUnit(name: String): String {
        return when {
            name == "Lakar / Timber" -> "PKR per ft"
            name.contains("Sheet") -> "PKR per sheet"
            name.contains("Tape") || name.contains("Profile") || name.contains("Patti") ||
                    name.contains("Pipe") || name.contains("Channel") -> "PKR per ft"
            name.contains("Silicone") || name.contains("Glue") || name.contains("Bond") ||
                    name.contains("Elfy") || name.contains("Jimsa") -> "PKR per tube/pack"
            name.contains("Screw Packet") -> "PKR per packet"
            name.contains("Screw") || name.contains("Nail") || name.contains("Keel") -> "PKR per pack"
            else -> "PKR per piece"
        }
    }

    private fun showRateEditor() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(root)
        root.addView(text("Material Rates / سامان کے موجودہ ریٹ", 23f))
        root.addView(text("یہ rates صرف calculation reference کے لیے ہیں۔ Bill میں شامل نہیں ہوں گے۔", 14f))

        val fields = linkedMapOf<String, EditText>()
        defaultRates.keys.forEach { name ->
            val unit = rateUnit(name)
            root.addView(text(name + " — " + unit, 16f))
            val e = field("Rate")
            e.setText(format(ratePrefs.getFloat(name, defaultRates[name]!!.toFloat()).toDouble()))
            root.addView(e)
            fields[name] = e
        }

        val save = button("Save Rates / ریٹ محفوظ کریں")
        root.addView(save)
        save.setOnClickListener {
            val editor = ratePrefs.edit()
            fields.forEach { (name, e) ->
                val value = e.text.toString().toDoubleOrNull()
                if (value != null && value >= 0) {
                    editor.putFloat(name, value.toFloat())
                }
            }
            editor.apply()
            Toast.makeText(this, "Rates updated / ریٹ اپڈیٹ ہو گئے", Toast.LENGTH_SHORT).show()
            showHome()
        }

        val back = button("Back")
        root.addView(back)
        back.setOnClickListener { showHome() }

        setContentView(scroll)
    }

    private fun expandPieces(input: List<CutPiece>): List<CutPiece> {
        val result = mutableListOf<CutPiece>()
        input.forEach { piece ->
            repeat(piece.quantity) {
                result.add(CutPiece(piece.name, piece.width, piece.height, 1, piece.material))
            }
        }
        return result
    }

    private fun fits(w: Double, h: Double): Boolean =
        w <= sheetWidth + 1e-9 && h <= sheetHeight + 1e-9

    private data class FreeRect(val x: Double, val y: Double, val width: Double, val height: Double)
    private data class WorkingSheet(
        val pieces: MutableList<PlacedPiece> = mutableListOf(),
        val free: MutableList<FreeRect> = mutableListOf(),
        var usedWidth: Double = 0.0,
        var usedHeight: Double = 0.0,
        val fromStoredRemnant: Boolean = false
    )

    // Guillotine packing: every cut divides one free rectangle into two
    // non-overlapping rectangles. These offcuts can accept later pieces.
    private fun calculateSheets(input: List<CutPiece>, materialType: String): List<SheetLayout> {
        val remaining = expandPieces(input)
            .sortedWith(compareByDescending<CutPiece> { it.width * it.height }
                .thenByDescending { max(it.width, it.height) })
            .toMutableList()

        val working = mutableListOf<WorkingSheet>()
        val remnantKey = "offcuts_" + materialType
        val stored = ratePrefs.getString(remnantKey, "") ?: ""
        val storedRects = stored.split(";").mapNotNull { entry ->
            val values = entry.split(",").mapNotNull { it.toDoubleOrNull() }
            if (values.size == 2 && values[0] > 0.0 && values[1] > 0.0) {
                FreeRect(0.0, 0.0, values[0], values[1])
            } else null
        }
        storedRects.forEach { rect ->
            val existing = WorkingSheet(fromStoredRemnant = true)
            existing.free.add(rect)
            working.add(existing)
        }

        for (piece in remaining) {
            var chosenSheet = -1
            var chosenRect = -1
            var chosenW = 0.0
            var chosenH = 0.0
            var chosenRotated = false
            var bestScore = Double.POSITIVE_INFINITY

            fun consider(sheetIndex: Int, rectIndex: Int, rect: FreeRect) {
                val orientations = listOf(
                    Triple(piece.width, piece.height, false),
                    Triple(piece.height, piece.width, true)
                )
                for ((w, h, rotated) in orientations.distinctBy { Pair(it.first, it.second) }) {
                    val requiredW = w + if (rect.width - w > 1e-9) kerf else 0.0
                    val requiredH = h + if (rect.height - h > 1e-9) kerf else 0.0
                    if (requiredW <= rect.width + 1e-9 && requiredH <= rect.height + 1e-9) {
                        val dw = rect.width - requiredW
                        val dh = rect.height - requiredH
                        val score = minOf(dw, dh) * 100000.0 + max(dw, dh)
                        if (score < bestScore) {
                            bestScore = score
                            chosenSheet = sheetIndex
                            chosenRect = rectIndex
                            chosenW = w
                            chosenH = h
                            chosenRotated = rotated
                        }
                    }
                }
            }

            // Search all existing sheet offcuts first, before opening a new sheet.
            for (si in working.indices) {
                for (ri in working[si].free.indices) {
                    consider(si, ri, working[si].free[ri])
                }
            }

            if (chosenSheet == -1) {
                val fresh = WorkingSheet()
                fresh.free.add(FreeRect(0.0, 0.0, sheetWidth, sheetHeight))
                working.add(fresh)
                val si = working.lastIndex
                for (ri in working[si].free.indices) {
                    consider(si, ri, working[si].free[ri])
                }            }

            if (chosenSheet == -1) {
                throw IllegalArgumentException(
                    "Piece ${piece.name} (${piece.width} × ${piece.height}) does not fit in 48 × 96."
                )
            }

            val target = working[chosenSheet]
            val freeRect = target.free.removeAt(chosenRect)
            target.pieces.add(
                PlacedPiece(
                    piece.name, chosenW, chosenH,
                    freeRect.x, freeRect.y, chosenRotated
                )
            )
            target.usedWidth = max(target.usedWidth, freeRect.x + chosenW)
            target.usedHeight = max(target.usedHeight, freeRect.y + chosenH)

            val remW = freeRect.width - chosenW
            val remH = freeRect.height - chosenH
            val gapX = if (remW > 1e-9) kerf else 0.0
            val gapY = if (remH > 1e-9) kerf else 0.0
            val rightW = remW - gapX
            val bottomH = remH - gapY

            // Choose a guillotine split that preserves the larger useful offcut.
            if (rightW > 1e-9 || bottomH > 1e-9) {
                val rightArea = rightW * freeRect.height
                val bottomArea = freeRect.width * bottomH
                if (rightArea >= bottomArea) {
                    if (rightW > 1e-9) {
                        target.free.add(FreeRect(
                            freeRect.x + chosenW + gapX, freeRect.y,
                            rightW, freeRect.height
                        ))
                    }
                    if (bottomH > 1e-9) {
                        target.free.add(FreeRect(
                            freeRect.x, freeRect.y + chosenH + gapY,
                            chosenW, bottomH
                        ))
                    }
                } else {
                    if (bottomH > 1e-9) {
                        target.free.add(FreeRect(
                            freeRect.x, freeRect.y + chosenH + gapY,
                            freeRect.width, bottomH
                        ))
                    }
                    if (rightW > 1e-9) {
                        target.free.add(FreeRect(
                            freeRect.x + chosenW + gapX, freeRect.y,
                            rightW, chosenH
                        ))
                    }
                }
            }
        }

        val layouts = working.map { sheet ->
            SheetLayout(
                sheet.pieces,
                sheet.usedWidth,
                sheet.usedHeight,
                sheet.free.filter { it.width > 1e-6 && it.height > 1e-6 }
                    .map { Remnant(it.width, it.height, it.x, it.y) },
                sheet.fromStoredRemnant
            )
        }
        // Persist every remaining offcut, including stored pieces not needed
        // for this calculation; show only stock actually used in this result.
        val allOffcuts = working.flatMap { sheet ->
            sheet.free.filter { it.width > 1e-6 && it.height > 1e-6 }
        }
        val encoded = allOffcuts.joinToString(";") {
            format(it.width) + "," + format(it.height)
        }
        pendingOffcuts[materialType] = encoded
        return layouts.filter { it.pieces.isNotEmpty() }
    }

    private fun calculateWorkshopMaterials(
        work: String,
        doorHeight: Double?,
        drawerCount: Int?,
        kitchenDoorCount: Int?,
        upwardDoorCount: Int?,
        kitchenHingeCount: Int?,
        channelSize: Int?,
        roomDoorHingeOverride: Int?
    ): List<MaterialLine> {
        val result = mutableListOf<MaterialLine>()

        if (work == "Room Door") {
            // Known sizes use the confirmed workshop rule. Other sizes require a manual count.
            val hinges = roomDoorHingeOverride?.toDouble() ?: when {
                doorHeight == 45.0 -> 4.0
                doorHeight != null && doorHeight <= 33.0 -> 3.0
                else -> 0.0
            }
            if (hinges > 0.0) {
                val note = if (roomDoorHingeOverride != null) "Manual hinge count entered by user" else "Confirmed workshop size rule"
                result.add(MaterialLine("Door Hinge / Qabza", hinges, "pcs", note))
                result.add(MaterialLine("1-inch Screw", hinges * 4.0, "pcs", "4 screws per qabza; room-door screw size"))
            }
        }

        if (work == "Kitchen Almari") {
            // Do not guess consumable quantities: add only counts explicitly entered
            // by the carpenter or quantities backed by a confirmed workshop rule.
            if ((kitchenDoorCount ?: 0) > 0) {
                result.add(MaterialLine("Kitchen Side-opening Doors", kitchenDoorCount!!.toDouble(), "doors", "Door count entered by user"))
            }
            if ((kitchenHingeCount ?: 0) > 0) {
                result.add(MaterialLine("Kitchen Hinge", kitchenHingeCount!!.toDouble(), "pcs", "Actual hinge count entered by user"))
                result.add(MaterialLine("1/2-inch Screw", kitchenHingeCount!!.toDouble() * 4.0, "pcs", "4 screws per hinge; kitchen screw size per workshop rule"))
            }
            // Gas-stay and drawer-channel quantities are intentionally not inferred.
            // Their fitting count depends on the actual design; enter confirmed quantities
            // as material lines once the manual hardware editor is available.
        }

        // Edge tape, profiles, adhesives and legs depend on the actual design.
        // They are deliberately not auto-filled with invented one-lot quantities.

        return result
    }

    private fun showCuttingResult(work: String, pieces: List<CutPiece>, materials: List<MaterialLine>) {
        pendingOffcuts.clear()
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(root)

        root.addView(text("Cutting Result", 24f))
        root.addView(text(work + " • Stock 48 × 96 inches", 17f))
        root.addView(text("Rule: Lamination = Box / باکس؛ Lasani = Door / دروازہ", 15f))
            root.addView(text("Room Door: 45-inch = 4 Qabza = 16 × 1-inch screws; 33-inch or less = 3 Qabza = 12 screws.", 13f))
        root.addView(text("Kerf: " + String.format("%.3f", kerf) + " inch", 14f))

        try {
            root.addView(text("Material / Hardware List", 20f))
            val materialQuantityFields = mutableListOf<Pair<MaterialLine, EditText>>()
            if (materials.isEmpty()) {
                root.addView(text("No automatic hardware rule matched the entered information.", 14f))
            } else {
                materials.forEach { line ->                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, dp(4), 0, dp(4))
                    }
                    row.addView(text(line.name + " (" + line.unit + ")", 16f))
                    val quantity = field("Quantity").apply {
                        inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                        setText(format(line.quantity))
                    }
                    row.addView(quantity)
                    if (line.note.isNotBlank()) row.addView(text(line.note, 12f))
                    root.addView(row)
                    materialQuantityFields.add(Pair(line, quantity))
                }
            }

            val groups = pieces.groupBy { it.material }
            groups.forEach { (materialType, materialPieces) ->
                root.addView(text("===== " + materialType + " Sheet =====", 21f))
                val sheets = calculateSheets(materialPieces, materialType)
                val fullSheetsUsed = sheets.count { !it.usedStoredRemnant }
                val storedRemnantsUsed = sheets.count { it.usedStoredRemnant }
                root.addView(text("New 48 × 96 sheets required: " + fullSheetsUsed, 18f))
                root.addView(text("Stored offcuts used: " + storedRemnantsUsed, 16f))
                val totalArea = materialPieces.sumOf { it.width * it.height * it.quantity }
                root.addView(text("Total required area: " + format(totalArea) + " sq.in", 15f))

                var fullSheetNumber = 0
                var remnantNumber = 0
                sheets.forEach { sheet ->
                    val heading = if (sheet.usedStoredRemnant) {
                        remnantNumber++
                        "Stored offcut " + remnantNumber
                    } else {
                        fullSheetNumber++
                        "New Sheet " + fullSheetNumber
                    }
                    root.addView(text(heading, 19f))
                    sheet.pieces.forEach { p ->
                        val rotation = if (p.rotated) " • rotated" else ""
                        root.addView(text(
                            p.name + ": " + format(p.width) + " × " + format(p.height) +
                                " at (" + format(p.x) + ", " + format(p.y) + ")" + rotation,
                            15f
                        ))
                    }
                    root.addView(text(
                        "Used bounding size: " + format(sheet.usedWidth) + " × " + format(sheet.usedHeight),
                        14f
                    ))
                    root.addView(text("Reusable offcuts / دوبارہ استعمال کے قابل ٹکڑے:", 15f))
                    if (sheet.leftovers.isEmpty()) {
                        root.addView(text("No rectangular offcut remains.", 13f))
                    } else {
                        sheet.leftovers.forEachIndexed { offcutIndex, offcut ->
                            root.addView(text(
                                (offcutIndex + 1).toString() + ". " +
                                    format(offcut.width) + " × " + format(offcut.height) + " inch",
                                14f
                            ))
                        }
                    }
                }
            }

            root.addView(text("Calculation is a preview. Inventory will not change until you finish this project.", 14f))
            val finish = button("Finish Project & Save Offcuts / کام مکمل، بچا سامان محفوظ کریں")
            root.addView(finish)
            finish.setOnClickListener {
                materialQuantityFields.forEach { (line, input) ->
                    val edited = input.text.toString().trim().toDoubleOrNull()
                    if (edited == null || !edited.isFinite() || edited < 0.0) {
                        input.error = "Enter a valid quantity (0 or more)"
                        Toast.makeText(this, "ہر سامان کی درست quantity درج کریں", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    line.quantity = edited
                }
                android.app.AlertDialog.Builder(this)
                    .setTitle("Finish this project?")
                    .setMessage("This will save the remaining offcuts as inventory for your next project. Do this only after this project is complete.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Finish & Save") { _, _ ->
                        val projectNameInput = EditText(this).apply {
                            hint = "Project name / پروجیکٹ کا نام"
                        }
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Name this project")
                            .setView(projectNameInput)
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Save Project") { _, _ ->
                                val projectName = projectNameInput.text.toString().trim()
                                    .ifBlank { "Project " + java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date()) }
                                saveProjectRecord(projectName, work, pieces, materials, pendingOffcuts)
                                val editor = ratePrefs.edit()
                                pendingOffcuts.forEach { (materialType, encoded) ->
                                    editor.putString("offcuts_" + materialType, encoded)
                                }
                                editor.apply()
                                pendingOffcuts.clear()
                                Toast.makeText(this, "Project and offcuts saved / پروجیکٹ اور بچا سامان محفوظ", Toast.LENGTH_LONG).show()
                                showHome()
                            }
                            .show()
                    }
                    .show()
            }
            val back = button("Back / Recalculate")
            root.addView(back)
            back.setOnClickListener { showHome() }
        } catch (e: IllegalArgumentException) {
            root.addView(text("Calculation error: " + e.message, 17f))
            val back = button("Back")
            root.addView(back)
            back.setOnClickListener { showHome() }
        }

        setContentView(scroll)
    }


    private var pendingBackupBytes: ByteArray? = null

    private fun showBackupRestoreOptions() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Backup / Restore Data")
            .setItems(arrayOf("Backup Data / بیک اپ بنائیں", "Restore Data / ڈیٹا واپس لائیں")) { _, which ->
                if (which == 0) createBackupFile() else openRestoreFile()
            }
            .show()
    }

    private fun createBackupFile() {
        try {
            val root = org.json.JSONObject()
            root.put("app", "Woodwork Material Calculator")
            root.put("version", 1)
            root.put("createdAt", System.currentTimeMillis())

            val prefsObject = org.json.JSONObject()
            ratePrefs.all.forEach { (key, value) ->
                val item = org.json.JSONObject()
                when (value) {
                    is String -> {
                        item.put("type", "string")
                        item.put("value", value)
                    }
                    is Float -> {
                        item.put("type", "float")
                        item.put("value", value.toDouble())                    }
                    is Int -> {
                        item.put("type", "int")
                        item.put("value", value)
                    }
                    is Long -> {
                        item.put("type", "long")
                        item.put("value", value)
                    }
                    is Boolean -> {
                        item.put("type", "boolean")
                        item.put("value", value)
                    }
                    is Set<*> -> {
                        item.put("type", "string_set")
                        val array = org.json.JSONArray()
                        value.forEach { entry -> if (entry != null) array.put(entry.toString()) }
                        item.put("value", array)
                    }
                }
                prefsObject.put(key, item)            }
            root.put("preferences", prefsObject)

            pendingBackupBytes = root.toString(2).toByteArray(Charsets.UTF_8)
            val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(
                    android.content.Intent.EXTRA_TITLE,
                    "woodwork_material_calculator_backup.json"
                )
            }
            startActivityForResult(intent, 4103)
        } catch (e: Exception) {
            Toast.makeText(this, "Backup failed: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun openRestoreFile() {
        val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, 4104)
    }

    private fun restoreBackupFromUri(uri: android.net.Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalArgumentException("Backup file could not be read")
            val root = org.json.JSONObject(String(raw, Charsets.UTF_8))
            if (root.optString("app") != "Woodwork Material Calculator") {
                throw IllegalArgumentException("This is not a Woodwork Material Calculator backup")
            }
            val prefsObject = root.optJSONObject("preferences")
                ?: throw IllegalArgumentException("Backup data is incomplete")

            val editor = ratePrefs.edit().clear()
            val keys = prefsObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = prefsObject.getJSONObject(key)
                when (item.optString("type")) {
                    "string" -> editor.putString(key, item.optString("value"))
                    "float" -> editor.putFloat(key, item.optDouble("value").toFloat())
                    "int" -> editor.putInt(key, item.optInt("value"))
                    "long" -> editor.putLong(key, item.optLong("value"))
                    "boolean" -> editor.putBoolean(key, item.optBoolean("value"))
                    "string_set" -> {
                        val array = item.optJSONArray("value") ?: org.json.JSONArray()
                        val set = linkedSetOf<String>()
                        for (i in 0 until array.length()) set.add(array.optString(i))
                        editor.putStringSet(key, set)
                    }
                    else -> throw IllegalArgumentException("Unknown backup data type for: $key")
                }
            }
            if (!editor.commit()) throw IllegalStateException("Could not save restored data")

            Toast.makeText(
                this,
                "Backup restored successfully / بیک اپ کامیابی سے واپس آ گیا",
                Toast.LENGTH_LONG
            ).show()
            showHome()
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Restore failed: " + (e.message ?: "Invalid backup"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun saveProjectRecord(
        projectName: String,
        work: String,
        pieces: List<CutPiece>,
        materials: List<MaterialLine>,
        offcuts: Map<String, String>
    ) {
        val id = System.currentTimeMillis().toString()
        val record = org.json.JSONObject()
        record.put("id", id)
        record.put("name", projectName)
        record.put("work", work)
        record.put("createdAt", System.currentTimeMillis())
        record.put("kerf", kerf)

        val pieceArray = org.json.JSONArray()
        pieces.forEach { piece ->
            pieceArray.put(org.json.JSONObject().apply {
                put("name", piece.name)
                put("width", piece.width)
                put("height", piece.height)
                put("quantity", piece.quantity)
                put("material", piece.material)
            })
        }
        record.put("pieces", pieceArray)

        val materialArray = org.json.JSONArray()
        materials.forEach { line ->
            materialArray.put(org.json.JSONObject().apply {
                put("name", line.name)
                put("quantity", line.quantity)
                put("unit", line.unit)
                put("note", line.note)
            })
        }
        record.put("materials", materialArray)

        val offcutObject = org.json.JSONObject()
        offcuts.forEach { (material, encoded) -> offcutObject.put(material, encoded) }
        record.put("offcuts", offcutObject)

        val savedIds = ratePrefs.getStringSet("saved_project_ids", emptySet())?.toMutableSet()
            ?: mutableSetOf()
        savedIds.add(id)
        ratePrefs.edit()
            .putString("project_" + id, record.toString())
            .putStringSet("saved_project_ids", savedIds)
            .apply()
    }

    private fun showProjectHistory() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))        }
        scroll.addView(root)
        root.addView(text("Saved Projects / محفوظہ پروجیکٹس", 23f))

        val ids = ratePrefs.getStringSet("saved_project_ids", emptySet())
            ?.toList()?.sortedDescending() ?: emptyList()
        if (ids.isEmpty()) {
            root.addView(text("ابھی کوئی پروجیکٹ محفوظ نہیں۔", 16f))
        } else {
            ids.forEach { id ->
                val raw = ratePrefs.getString("project_" + id, null)
                if (raw != null) {
                    try {
                        val record = org.json.JSONObject(raw)
                        val name = record.optString("name", "Project")
                        val work = record.optString("work", "")
                        val date = java.text.SimpleDateFormat(
                            "dd-MM-yyyy  HH:mm", java.util.Locale.getDefault()
                        ).format(java.util.Date(record.optLong("createdAt")))
                        val open = button("$name  •  $date")
                        root.addView(open)
                        root.addView(text(work, 13f))
                        open.setOnClickListener {
                            val detail = StringBuilder()
                            detail.append("Work: ").append(work).append("\n\n")
                            detail.append("Cutting Pieces:\n")
                            val pieces = record.optJSONArray("pieces") ?: org.json.JSONArray()
                            for (i in 0 until pieces.length()) {
                                val p = pieces.getJSONObject(i)
                                detail.append(p.optString("name")).append(" — ")
                                    .append(p.optString("width")).append(" × ")
                                    .append(p.optString("height")).append(" inch × ")
                                    .append(p.optInt("quantity")).append(" [")
                                    .append(p.optString("material")).append("]\n")
                            }
                            detail.append("\nMaterial / Hardware:\n")
                            val materials = record.optJSONArray("materials") ?: org.json.JSONArray()
                            for (i in 0 until materials.length()) {
                                val m = materials.getJSONObject(i)
                                detail.append(m.optString("name")).append(": ")
                                    .append(m.optString("quantity")).append(" ")
                                    .append(m.optString("unit")).append("\n")
                            }
                            android.app.AlertDialog.Builder(this)
                                .setTitle(name)
                                .setMessage(detail.toString())
                                .setNegativeButton("Close", null)
                                .setPositiveButton("Export Bill") { _, _ -> showExportOptions(record, name) }
                                .show()
                        }
                    } catch (_: Exception) {
                        root.addView(text("A saved project record could not be opened.", 13f))
                    }
                }
            }
        }

        val back = button("Back")
        root.addView(back)
        back.setOnClickListener { showHome() }
        setContentView(scroll)
    }

    private var pendingExportBytes: ByteArray? = null

    private fun showExportOptions(record: org.json.JSONObject, projectName: String) {
        val choices = arrayOf("PDF", "PNG", "JPG")
        android.app.AlertDialog.Builder(this).setTitle("Export bill").setItems(choices) { _, which ->
            val mime = when (which) { 0 -> "application/pdf"; 1 -> "image/png"; else -> "image/jpeg" }
            exportSavedProject(record, projectName, mime)
        }.show()
    }

    private fun exportSavedProject(record: org.json.JSONObject, projectName: String, mime: String) {
        try {
            val lines = mutableListOf<Pair<String, Boolean>>()
            fun addLine(value: String, bold: Boolean = false) {
                lines.add(Pair(value, bold))
            }

            addLine("WOODWORK MATERIAL CALCULATOR", true)
            addLine(projectName, true)
            val date = java.text.SimpleDateFormat(
                "dd-MM-yyyy HH:mm", java.util.Locale.getDefault()
            ).format(java.util.Date(record.optLong("createdAt")))
            addLine("Date: " + date)
            addLine("Work: " + record.optString("work"))
            addLine("Stock: 48 x 96 inches    Kerf: " + record.optString("kerf"))
            addLine("CUTTING PIECES", true)

            val pieces = record.optJSONArray("pieces") ?: org.json.JSONArray()
            val exportAreaByMaterial = linkedMapOf<String, Double>()
            for (i in 0 until pieces.length()) {
                val p = pieces.getJSONObject(i)
                val materialType = p.optString("material")
                val pieceArea = p.optDouble("width") * p.optDouble("height") * p.optInt("quantity")
                exportAreaByMaterial[materialType] =
                    (exportAreaByMaterial[materialType] ?: 0.0) + pieceArea
                addLine(
                    p.optString("name") + " | " +
                            p.optString("width") + " x " + p.optString("height") +
                            " in | Qty " + p.optInt("quantity") +
                            " | " + materialType
                )
            }
            exportAreaByMaterial.forEach { (materialType, area) ->
                addLine(
                    materialType + " total required area: " + format(area) + " sq.in"
                )
            }

            addLine("MATERIAL / HARDWARE", true)
            val materials = record.optJSONArray("materials") ?: org.json.JSONArray()
            for (i in 0 until materials.length()) {
                val m = materials.getJSONObject(i)
                addLine(
                    m.optString("name") + ": " +
                            m.optString("quantity") + " " + m.optString("unit")
                )
            }
            addLine("Reference rates are not included in this bill.")

            val pageWidthPx = 1240
            val lineHeight = 48
            val topBottom = 120
            val bitmapHeight = max(1754, topBottom + lines.size * lineHeight)
            val bitmap = android.graphics.Bitmap.createBitmap(
                pageWidthPx,
                bitmapHeight,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.BLACK
                textSize = 30f
            }

            var y = 90f
            fun drawWrapped(value: String, bold: Boolean = false) {
                paint.typeface = if (bold) {
                    android.graphics.Typeface.DEFAULT_BOLD
                } else {
                    android.graphics.Typeface.DEFAULT
                }
                val words = value.split(" ")
                var current = ""
                for (word in words) {
                    val next = if (current.isEmpty()) word else current + " " + word
                    if (paint.measureText(next) > 1120 && current.isNotEmpty()) {
                        canvas.drawText(current, 60f, y, paint)
                        y += 42f
                        current = word
                    } else {
                        current = next
                    }
                }
                if (current.isNotEmpty()) {
                    canvas.drawText(current, 60f, y, paint)
                    y += lineHeight
                }
            }

            lines.forEach { (value, bold) -> drawWrapped(value, bold) }

            val output = java.io.ByteArrayOutputStream()
            if (mime == "application/pdf") {
                val pdf = android.graphics.pdf.PdfDocument()
                val a4Width = 595
                val a4Height = 842
                val scale = a4Width.toFloat() / bitmap.width.toFloat()
                val scaledPageHeight = (bitmap.height * scale).toInt()
                var sourceTop = 0
                var pageNumber = 1
                while (sourceTop < bitmap.height) {
                    val sourceHeight = minOf(
                        bitmap.height - sourceTop,
                        (a4Height / scale).toInt()
                    )
                    val page = pdf.startPage(
                        android.graphics.pdf.PdfDocument.PageInfo.Builder(
                            a4Width, a4Height, pageNumber
                        ).create()
                    )
                    val src = android.graphics.Rect(
                        0, sourceTop, bitmap.width, sourceTop + sourceHeight
                    )
                    val dst = android.graphics.Rect(
                        0, 0, a4Width, (sourceHeight * scale).toInt()
                    )
                    page.canvas.drawBitmap(bitmap, src, dst, null)
                    pdf.finishPage(page)
                    sourceTop += sourceHeight
                    pageNumber++
                }
                pdf.writeTo(output)
                pdf.close()
            } else {
                val fmt = if (mime == "image/png") {
                    android.graphics.Bitmap.CompressFormat.PNG
                } else {
                    android.graphics.Bitmap.CompressFormat.JPEG
                }
                bitmap.compress(fmt, 95, output)
            }

            bitmap.recycle()
            pendingExportBytes = output.toByteArray()
            val ext = when (mime) {
                "application/pdf" -> "pdf"
                "image/png" -> "png"
                else -> "jpg"
            }
            val safe = projectName.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val intent = android.content.Intent(
                android.content.Intent.ACTION_CREATE_DOCUMENT
            ).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = mime
                putExtra(
                    android.content.Intent.EXTRA_TITLE,
                    safe + "_bill." + ext
                )
            }
            startActivityForResult(intent, 4102)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Export failed: " + e.message,
                Toast.LENGTH_LONG
            ).show()
        }
    }
    @Deprecated("Deprecated API; kept for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4110) {
            if (resultCode == RESULT_OK) showHome()
            return
        }
        if (requestCode == 4102) {
            val bytes = pendingExportBytes; pendingExportBytes = null
            if (resultCode == RESULT_OK && data?.data != null && bytes != null) {
                try { contentResolver.openOutputStream(data.data!!)?.use { it.write(bytes) }; Toast.makeText(this, "Bill exported successfully", Toast.LENGTH_LONG).show() }
                catch (e: Exception) { Toast.makeText(this, "Could not save bill: " + e.message, Toast.LENGTH_LONG).show() }
            }
        } else if (requestCode == 4103) {
            val bytes = pendingBackupBytes; pendingBackupBytes = null
            if (resultCode == RESULT_OK && data?.data != null && bytes != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.use { it.write(bytes) }
                    Toast.makeText(this, "Backup saved successfully / بیک اپ محفوظ ہو گیا", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Could not save backup: " + e.message, Toast.LENGTH_LONG).show()
                }
            }
        } else if (requestCode == 4104) {
            if (resultCode == RESULT_OK && data?.data != null) {
                android.app.AlertDialog.Builder(this)
                    .setTitle("Restore backup?")
                    .setMessage("Current local calculator data will be replaced by the selected backup.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Restore") { _, _ ->
                        restoreBackupFromUri(data.data!!)
                    }
                    .show()
            }
        }
    }
    private fun format(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format("%.2f", value)
}