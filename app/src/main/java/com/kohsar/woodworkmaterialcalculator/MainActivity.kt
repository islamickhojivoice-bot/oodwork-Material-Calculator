package com.kohsar.woodworkmaterialcalculator

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.ceil

data class MaterialLine(val name:String,var qty:Double,var unit:String)

class MainActivity: AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); showHome() }

    private fun showHome() {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,32,32,32)}
        root.addView(TextView(this).apply{text="Woodwork Material Calculator";textSize=26f})
        root.addView(TextView(this).apply{text="Offline • Sheet stock 48×96 inches";textSize=16f})
        val work=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Dressing Almari","Kitchen Almari","Room Door","Custom Work"))}
        root.addView(work)
        fun field(h:String)=EditText(this).apply{hint=h}
        val w=field("Width (inches)"); val h=field("Height (inches)"); val d=field("Depth (inches)")
        root.addView(w);root.addView(h);root.addView(d)
        val calc=Button(this).apply{text="Calculate Material"}
        root.addView(calc)
        calc.setOnClickListener{
            val width=w.text.toString().toDoubleOrNull()?:0.0
            val height=h.text.toString().toDoubleOrNull()?:0.0
            val depth=d.text.toString().toDoubleOrNull()?:0.0
            showResult(work.selectedItem.toString(),width,height,depth)
        }
        setContentView(root)
    }

    private fun showResult(type:String,width:Double,height:Double,depth:Double) {
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,24,24,24)}
        root.addView(TextView(this).apply{text="$type  $width×$height  Depth $depth";textSize=20f})
        val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        root.addView(list)
        val lines=mutableListOf<MaterialLine>()
        if(type=="Dressing Almari") {
            lines.add(MaterialLine("Side pieces",2.0,"pcs"))
            lines.add(MaterialLine("48×96 sheet stock",ceil((height*2)/48.0),"sheets"))
        }
        if(type=="Kitchen Almari" && depth>0 && depth<=12) lines.add(MaterialLine("12-inch kitchen pieces",ceil(width/12.0),"pcs"))
        if(type=="Room Door") {
            val hinges=if(height>33)4 else 3
            lines.add(MaterialLine("Qabza",hinges.toDouble(),"pcs"))
            lines.add(MaterialLine("1-inch screws (4 per qabza)",hinges*4.0+2,"pcs"))
            lines.add(MaterialLine("1½-inch screws",hinges*4.0+2,"pcs"))
        }
        if(lines.isEmpty()) lines.add(MaterialLine("Custom material",1.0,"pcs"))
        lines.forEach { item -> list.addView(TextView(this).apply{text=item.name+": "+item.qty+" "+item.unit;textSize=17f;setPadding(12,12,12,12)})}
        val add=Button(this).apply{text="Add Your Own Material / اپنا سامان شامل کریں"}
        root.addView(add); add.setOnClickListener{addCustomMaterial(root,list)}
        val back=Button(this).apply{text="Back"};root.addView(back);back.setOnClickListener{showHome()}
        setContentView(root)
    }

    private fun addCustomMaterial(root:LinearLayout,list:LinearLayout){
        val name=EditText(this).apply{hint="Material name / سامان کا نام"}
        val qty=EditText(this).apply{hint="Quantity / مقدار"}
        val unit=EditText(this).apply{hint="Unit / اکائی"}
        val add=Button(this).apply{text="Add"}
        root.addView(name);root.addView(qty);root.addView(unit);root.addView(add)
        add.setOnClickListener{
            list.addView(TextView(this).apply{text=name.text.toString()+": "+qty.text.toString()+" "+unit.text.toString();textSize=17f;setPadding(12,12,12,12)})
            name.setText("");qty.setText("");unit.setText("")
        }
    }
}
