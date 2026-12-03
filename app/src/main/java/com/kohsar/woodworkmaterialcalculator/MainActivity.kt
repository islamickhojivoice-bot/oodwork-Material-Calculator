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
    val quantity: Int
)

data class PlacedPiece(
    val name: String,
    val width: Double,
    val height: Double,
    val x: Double,
    val y: Double,
    val rotated: Boolean
)

data class SheetLayout(
    val pieces: MutableList<PlacedPiece>,
    val usedWidth: Double,
    val usedHeight: Double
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

        root.addView(text("Material / Sheet Type", 16f))
        val material = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("UV", "Lasani", "Press", "Lamination")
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

        root.addView(text("Work / Item", 16f))
        val work = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf(
                    "Dressing Almari",
                    "Kitchen Almari",
                    "Room Door",
                    "Custom Work"
                )
            )
        }
        root.addView(work)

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
        fun addCountField(label: String, input: EditText) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(text(label, 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(row)
        }
        addCountField("Kitchen doors", kitchenDoorCount)
        addCountField("Upward doors", upwardDoorCount)
        addCountField("Kitchen hinges (actual count)", kitchenHingeCount)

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
            row.addView(name)
            row.addView(width)
            row.addView(height)
            row.addView(qty)
            pieceContainer.addView(row)
        }

        addPieceRow()
        addPieceRow()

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
                val width = (row.getChildAt(1) as EditText).text.toString().toDoubleOrNull()
                val height = (row.getChildAt(2) as EditText).text.toString().toDoubleOrNull()
                val qty = (row.getChildAt(3) as EditText).text.toString().toIntOrNull()

                if (name.isNotEmpty() && width != null && height != null && qty != null && qty > 0) {
                    pieces.add(CutPiece(name, width, height, qty))
                }
            }

            val k = kerfField.text.toString().toDoubleOrNull()
            kerf = if (k != null && k >= 0) k else 0.125

            if (pieces.isEmpty()) {
                Toast.makeText(this, "کم از کم ایک piece درج کریں", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val materials = calculateWorkshopMaterials(
                work.selectedItem.toString(),
                doorHeight.text.toString().toDoubleOrNull(),
                drawerCount.text.toString().toIntOrNull(),
                kitchenDoorCount.text.toString().toIntOrNull(),
                upwardDoorCount.text.toString().toIntOrNull(),
                kitchenHingeCount.text.toString().toIntOrNull(),
                channelSize.selectedItem.toString().toIntOrNull()
            )
            showCuttingResult(
                material.selectedItem.toString(),
                work.selectedItem.toString(),
                pieces,
                materials
            )
        }

        root.addView(text("مثال: 18 × 96 کے 2 pieces ایک 48 × 96 sheet میں آ سکتے ہیں؛ بچا ہوا حصہ بھی result میں دکھایا جائے گا۔", 13f))
        setContentView(scroll)
    }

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
                result.add(CutPiece(piece.name, piece.width, piece.height, 1))
            }
        }
        return result
    }

    private fun fits(w: Double, h: Double): Boolean =
        w <= sheetWidth + 1e-9 && h <= sheetHeight + 1e-9

    private fun packSheet(pieces: MutableList<CutPiece>): SheetLayout? {
        if (pieces.isEmpty()) return null

        val placed = mutableListOf<PlacedPiece>()
        var x = 0.0
        var y = 0.0
        var rowHeight = 0.0
        var usedWidth = 0.0
        var usedHeight = 0.0

        for (piece in pieces) {
            val normalW = piece.width
            val normalH = piece.height
            val rotatedW = piece.height
            val rotatedH = piece.width

            var pw = normalW
            var ph = normalH
            var rotated = false

            if (!fits(pw, ph)) {
                if (fits(rotatedW, rotatedH)) {
                    pw = rotatedW
                    ph = rotatedH
                    rotated = true
                } else {
                    return null
                }
            }

            if (x > 0 && x + pw > sheetWidth + 1e-9) {
                x = 0.0
                y += rowHeight + kerf
                rowHeight = 0.0
            }

            if (y + ph > sheetHeight + 1e-9) {
                return null
            }

            placed.add(
                PlacedPiece(
                    piece.name,
                    pw,
                    ph,
                    x,
                    y,
                    rotated
                )
            )

            x += pw + kerf
            rowHeight = max(rowHeight, ph)
            usedWidth = max(usedWidth, x - kerf)
            usedHeight = max(usedHeight, y + ph)
        }

        return SheetLayout(placed, usedWidth, usedHeight)
    }

    private fun calculateSheets(input: List<CutPiece>): List<SheetLayout> {
        val remaining = expandPieces(input)
            .sortedByDescending { max(it.width, it.height) }
            .toMutableList()

        val sheets = mutableListOf<SheetLayout>()

        while (remaining.isNotEmpty()) {
            var bestIndices: List<Int> = emptyList()
            var bestLayout: SheetLayout? = null

            for (start in remaining.indices) {
                val trialPieces = mutableListOf<CutPiece>()
                val trialIndices = mutableListOf<Int>()

                for (i in start until remaining.size) {
                    val candidate = remaining[i]
                    val test = trialPieces.toMutableList()
                    test.add(candidate)
                    val layout = packSheet(test) ?: continue

                    trialPieces.add(candidate)
                    trialIndices.add(i)

                    if (trialIndices.size > bestIndices.size) {
                        bestIndices = trialIndices.toList()
                        bestLayout = layout
                    }
                }
            }

            if (bestLayout == null || bestIndices.isEmpty()) {
                throw IllegalArgumentException(
                    "Piece " + remaining.first().name + " (" +
                            remaining.first().width + " × " +
                            remaining.first().height +
                            ") does not fit in 48 × 96."
                )
            }

            sheets.add(bestLayout)
            bestIndices.sortedDescending().forEach { index ->
                remaining.removeAt(index)
            }
        }

        return sheets
    }

    private fun calculateWorkshopMaterials(
        work: String,
        doorHeight: Double?,
        drawerCount: Int?,
        kitchenDoorCount: Int?,
        upwardDoorCount: Int?,
        kitchenHingeCount: Int?,
        channelSize: Int?
    ): List<MaterialLine> {
        val result = mutableListOf<MaterialLine>()

        if (work == "Room Door" && doorHeight != null) {
            val hinges = when {
                doorHeight == 45.0 -> 4.0
                doorHeight <= 33.0 -> 3.0
                else -> 0.0
            }
            if (hinges > 0) {
                result.add(MaterialLine("Door Hinge / Qabza", hinges, "pcs", "Workshop rule"))
                result.add(MaterialLine("Hinge Screw", hinges * 4.0, "pcs", "4 screws per qabza"))
            }
        }

        if ((drawerCount ?: 0) > 0) {
            val drawers = drawerCount!!.toDouble()
            result.add(MaterialLine("Chadar Handle", drawers * 2.0, "pcs", "2 handles per drawer"))
            result.add(MaterialLine("1-inch Screw", drawers * 8.0, "pcs", "8 screws per handles"))
        }

        if (work == "Kitchen Almari") {
            result.add(MaterialLine("PVC Edge Tape", 1.0, "lot", "Enter/edit actual running length after edge measurement"))
            result.add(MaterialLine("Gola / Aluminium Profile", 1.0, "lot", "Enter/edit actual running length after measurement"))
            result.add(MaterialLine("L- Patti / کونی", 1.0, "lot", "Front edge support; enter actual length"))
            result.add(MaterialLine("Silicone", 1.0, "tube", "Provisional allowance; edit to actual use"))
            result.add(MaterialLine("Glue / Gilue", 1.0, "pack", "Provisional allowance; edit to actual use"))
            result.add(MaterialLine("Samad Bond", 1.0, "pack", "Provisional allowance; edit to actual use"))
            if ((kitchenDoorCount ?: 0) > 0) {
                result.add(MaterialLine("Kitchen Side-opening Doors", kitchenDoorCount!!.toDouble(), "doors", "Door count entered by user"))
            }
            if ((kitchenHingeCount ?: 0) > 0) {
                result.add(MaterialLine("Kitchen Hinge", kitchenHingeCount!!.toDouble(), "pcs", "Actual hinge count entered by user"))
                result.add(MaterialLine("1/2-inch Screw", kitchenHingeCount!!.toDouble() * 4.0, "pcs", "4 screws per hinge; kitchen screw size per workshop rule"))
            }
            if ((upwardDoorCount ?: 0) > 0) {
                result.add(MaterialLine("Lift-Up / Gas Stay Mechanism", upwardDoorCount!!.toDouble(), "sets", "One set per upward door as editable starting quantity"))
            }
            if ((drawerCount ?: 0) > 0 && channelSize != null) {
                result.add(MaterialLine("Drawer Channel " + channelSize + "-inch", drawerCount!!.toDouble(), "sets", "One pair/set per drawer; verify actual fitting"))
            }
            result.add(MaterialLine("Kitchen Leg / Paye", 1.0, "lot", "Quantity depends on base layout; edit after layout"))
        }

        if (work == "Dressing Almari") {
            result.add(MaterialLine("PVC Edge Tape", 1.0, "roll/lot", "Almari edge finishing; exact quantity remains editable"))
            result.add(MaterialLine("Glue / Gilue", 1.0, "pack", "Assembly allowance"))
            result.add(MaterialLine("Samad Bond", 1.0, "pack", "Assembly allowance"))
        }

        return result
    }

    private fun showCuttingResult(material: String, work: String, pieces: List<CutPiece>, materials: List<MaterialLine>) {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(root)

        root.addView(text("Cutting Result", 24f))
        root.addView(text(work + " • " + material + " • Stock 48 × 96", 17f))
        root.addView(text("Kerf: " + String.format("%.3f", kerf) + " inch", 14f))

        try {
            val sheets = calculateSheets(pieces)

            root.addView(text("Material / Hardware List", 20f))
            if (materials.isEmpty()) {
                root.addView(text("No automatic hardware rule matched the entered information.", 14f))
            } else {
                materials.forEach { line ->
                    val note = if (line.note.isNotEmpty()) " — " + line.note else ""
                    root.addView(
                        text(line.name + ": " + format(line.quantity) + " " + line.unit + note, 15f)
                    )
                }
            }

            root.addView(text("Sheets required: " + sheets.size, 20f))

            sheets.forEachIndexed { index, sheet ->
                root.addView(text("Sheet " + (index + 1), 19f))
                sheet.pieces.forEach { p ->
                    val rotation = if (p.rotated) " • rotated" else ""
                    root.addView(
                        text(
                            p.name + ": " + format(p.width) + " × " + format(p.height) +
                                    " at (" + format(p.x) + ", " + format(p.y) + ")" + rotation,
                            15f
                        )
                    )
                }

                val leftW = max(0.0, sheetWidth - sheet.usedWidth)
                val leftH = max(0.0, sheetHeight - sheet.usedHeight)
                root.addView(
                    text(
                        "Used: " + format(sheet.usedWidth) + " × " + format(sheet.usedHeight) +
                                " | remaining edge: " + format(leftW) + " × " + format(leftH),
                        14f
                    )
                )
            }

            val back = button("Back / دوبارہ Calculation")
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

    private fun format(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format("%.2f", value)
}
