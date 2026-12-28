package com.multimediabrowser

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

internal class SoundRows(host:Activity,rows:List<String>,private val selected:Int = -1):
    ArrayAdapter<String>(host,android.R.layout.simple_list_item_1,rows) {
    override fun getView(position:Int,convertView:View?,parent:ViewGroup):View {
        val cell=super.getView(position,convertView,parent) as TextView
        val d=context.resources.displayMetrics.density
        val active=selected==position
        cell.text=getItem(position).orEmpty() + if(active) "    ✓" else ""
        cell.setTextColor(if(active) 0xff9ff8e7.toInt() else 0xffedf4ff.toInt())
        cell.setBackgroundResource(if(active) R.drawable.sg_chip else R.drawable.sg_idle)
        cell.gravity=Gravity.CENTER_VERTICAL or Gravity.START
        cell.textSize=16f
        cell.setPadding((18*d).toInt(),0,(16*d).toInt(),0)
        cell.minHeight=(54*d).toInt()
        Aurora.style(cell)
        return cell
    }
}
