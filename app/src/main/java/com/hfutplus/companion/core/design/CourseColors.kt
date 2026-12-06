package com.hfutplus.companion.core.design

import androidx.compose.ui.graphics.Color

data class CourseColors(
    val container: Color,
    val content: Color,
    val accent: Color,
)

private val palettes = listOf(
    CourseColors(Color(0xFFF6A875), Color(0xFF4B2411), Orange),
    CourseColors(Color(0xFF9DCEA7), Color(0xFF173A20), Green),
    CourseColors(Color(0xFF8EC4EC), Color(0xFF12344F), Blue),
    CourseColors(Color(0xFFF2A6AC), Color(0xFF4A1A1E), Pink),
    CourseColors(Color(0xFFC3B2E2), Color(0xFF2D1F47), Purple),
    CourseColors(Color(0xFF8ED0C8), Color(0xFF123B37), Color(0xFF4FA89E)),
)

fun courseColors(index: Int): CourseColors = palettes[((index % palettes.size) + palettes.size) % palettes.size]
