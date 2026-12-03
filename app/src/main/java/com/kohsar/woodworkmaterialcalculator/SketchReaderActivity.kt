package com.kohsar.woodworkmaterialcalculator

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class SketchReaderActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var detected: EditText
    private lateinit var pieces: EditText

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) { status.text = "No image selected."; return@registerForActivityResult }
        status.text = "Reading sketch…"
        try {
            val image = InputImage.fromFilePath(this, uri)
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                .addOnSuccessListener { result ->
                    detected.setText(result.text)
                    pieces.setText(makeEditableRows(result.text))
                    status.text = if (result.text.isBlank()) "No clear text found. Enter dimensions manually."
                    else "Text found. Pencil handwriting may be misread—check every value."
                }
                .addOnFailureListener { status.text = "Reading failed: ${it.localizedMessage}" }
        } catch (e: Exception) { status.text = "Image error: ${e.localizedMessage}" }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24) }
        scroll.addView(root)
        root.addView(TextView(this).apply { text = "Read Almari Sketch / الماری کا خاکہ پڑھیں"; textSize = 22f })
        root.addView(TextView(this).apply { text = "Choose a clear photo. Detected text and sizes can be corrected before calculation."; textSize = 15f })
        root.addView(Button(this).apply { text = "Choose Sketch Photo / تصویر منتخب کریں" }.also { it.setOnClickListener { imagePicker.launch("image/*") } })
        status = TextView(this).apply { text = "Select a sketch photo."; textSize = 14f }
        root.addView(status)
        root.addView(TextView(this).apply { text = "Detected text (editable)"; textSize = 17f })
        detected = EditText(this).apply { minLines = 4; gravity = Gravity.TOP; hint = "Recognized writing" }
        root.addView(detected, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(TextView(this).apply { text = "Piece rows: Name|Width|Height|Qty|Material"; textSize = 17f })
        pieces = EditText(this).apply { minLines = 6; gravity = Gravity.TOP; setText("Side|18|96|2|Lamination") }
        root.addView(pieces)
        root.addView(TextView(this).apply { text = "One piece per line. Example: Side|18|96|2|Lamination. Materials: Lamination, Lasani, UV, Press."; textSize = 13f })
        val use = Button(this).apply { text = "Use Pieces in Calculator / کیلکولیٹر میں بھیجیں" }
        root.addView(use)
        use.setOnClickListener {
            val array = org.json.JSONArray()
            for ((index,line) in pieces.text.toString().lines().filter { it.isNotBlank() }.withIndex()) {
                val c = line.split("|").map { it.trim() }
                if (c.size < 4) { Toast.makeText(this, "Line ${index+1}: Name|Width|Height|Qty|Material", Toast.LENGTH_LONG).show(); return@setOnClickListener }
                val w=c[1].toDoubleOrNull(); val h=c[2].toDoubleOrNull(); val q=c[3].toIntOrNull()
                if (c[0].isBlank() || w==null || h==null || q==null || w<=0 || h<=0 || q<=0) {
                    Toast.makeText(this, "Line ${index+1}: correct name, size and quantity.", Toast.LENGTH_LONG).show(); return@setOnClickListener
                }
                val m=c.getOrNull(4)?.takeIf { it in listOf("Lamination","Lasani","UV","Press") } ?: "Lamination"
                array.put(org.json.JSONObject().apply { put("name",c[0]); put("width",w); put("height",h); put("quantity",q); put("material",m) })
            }
            if (array.length()==0) { Toast.makeText(this,"Enter at least one piece.",Toast.LENGTH_LONG).show(); return@setOnClickListener }
            getSharedPreferences("material_rates", MODE_PRIVATE).edit().putString("pending_sketch_pieces",array.toString()).apply()
            setResult(Activity.RESULT_OK); finish()
        }
        root.addView(Button(this).apply { text="Back"; setOnClickListener { finish() } })
        setContentView(scroll)
    }

    private fun makeEditableRows(text: String): String {
        val regex=Regex("(\\d{1,3}(?:\\.\\d+)?)\\s*[xX×*]\\s*(\\d{1,3}(?:\\.\\d+)?)")
        val found=regex.findAll(text).toList()
        if(found.isEmpty()) return "Piece 1|||1|Lamination"
        return found.mapIndexed { i,m ->
            val prefix=text.substring(maxOf(0,m.range.first-28),m.range.first).lineSequence().lastOrNull().orEmpty().trim()
            val name=prefix.takeLast(18).replace("|"," ").ifBlank { "Piece ${i+1}" }
            "$name|${m.groupValues[1]}|${m.groupValues[2]}|1|Lamination"
        }.distinct().joinToString("\n")
    }
}
