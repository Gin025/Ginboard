package com.gin.ginboard

import android.content.Context

object LearnStore {
    private fun sp(c: Context) = c.getSharedPreferences("ginboard_learn", Context.MODE_PRIVATE)

    fun load(c: Context): String = sp(c).getString("userDict", "") ?: ""

    fun gen(c: Context): Int = sp(c).getInt("gen", 0)

    fun save(c: Context, data: String) {
        sp(c).edit().putString("userDict", data).apply()
    }

    fun clear(c: Context) {
        val s = sp(c)
        s.edit().putString("userDict", "").putInt("gen", s.getInt("gen", 0) + 1).apply()
    }
}
