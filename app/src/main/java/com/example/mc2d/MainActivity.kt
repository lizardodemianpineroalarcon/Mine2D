package com.example.mc2d

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private external fun nativeInitWorld()
    private external fun nativeGetBlock(x: Int, y: Int): Int
    private external fun nativeSetBlock(x: Int, y: Int, blockId: Int): Boolean
    private external fun nativeRunJsScript(jsCode: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        System.loadLibrary("core_rust")
        System.loadLibrary("mc2d_bridge")

        nativeInitWorld()

        val jsContent = assets.open("scripts/world_rules.js").bufferedReader().use { it.readText() }
        nativeRunJsScript(jsContent)

        setContentView(WorldView2D(this))
    }

    private inner class WorldView2D(context: Context) : View(context) {
        private val paint = Paint()
        private val tileSize = 32f
        private var cameraX = 0f
        private var cameraY = 8f * tileSize
        private var lastTouchX = 0f
        private var lastTouchY = 0f
        private var moved = false

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.rgb(120, 195, 255)) // Cielo

            val startCol = (cameraX / tileSize).toInt().coerceAtLeast(0)
            val endCol = startCol + (width / tileSize).toInt() + 2

            val startRow = (cameraY / tileSize).toInt().coerceAtLeast(0)
            val endRow = startRow + (height / tileSize).toInt() + 2

            for (y in startRow..endRow) {
                for (x in startCol..endCol) {
                    val block = nativeGetBlock(x, y)
                    if (block == 0) continue

                    paint.color = when (block) {
                        1 -> Color.rgb(76, 175, 80)   // Pasto
                        2 -> Color.rgb(121, 85, 72)   // Tierra
                        3 -> Color.rgb(117, 117, 117) // Piedra
                        else -> Color.MAGENTA
                    }

                    val left = x * tileSize - cameraX
                    val top = y * tileSize - cameraY
                    canvas.drawRect(left, top, left + tileSize - 1f, top + tileSize - 1f, paint)
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastTouchX
                    val dy = event.y - lastTouchY
                    if (kotlin.math.abs(dx) > 8f || kotlin.math.abs(dy) > 8f) {
                        moved = true
                    }
                    cameraX = (cameraX - dx).coerceAtLeast(0f)
                    cameraY = (cameraY - dy).coerceAtLeast(0f)
                    lastTouchX = event.x
                    lastTouchY = event.y
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val worldX = ((event.x + cameraX) / tileSize).toInt()
                        val worldY = ((event.y + cameraY) / tileSize).toInt()
                        val current = nativeGetBlock(worldX, worldY)
                        // Si hay bloque, lo rompe (0); si es aire, coloca pasto (1)
                        val nextBlock = if (current != 0) 0 else 1
                        nativeSetBlock(worldX, worldY, nextBlock)
                        Toast.makeText(
                            context,
                            "Bloque ($worldX, $worldY) -> $nextBlock",
                            Toast.LENGTH_SHORT
                        ).show()
                        invalidate()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        init {
            System.loadLibrary("core_rust")
            System.loadLibrary("mc2d_bridge")
        }
    }
}
