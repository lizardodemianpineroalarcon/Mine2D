package com.example.mc2d

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private external fun nativeInitWorld()
    private external fun nativeStepPhysics(dt: Float)
    private external fun nativeSetMove(dirX: Float)
    private external fun nativeJump()
    private external fun nativeSetHandBlock(blockId: Int)
    private external fun nativeGetPlayerX(): Float
    private external fun nativeGetPlayerY(): Float
    private external fun nativeGetBlock(x: Int, y: Int): Int
    private external fun nativeBreakBlock(x: Int, y: Int): Boolean
    private external fun nativePlaceBlock(x: Int, y: Int): Boolean
    private external fun nativeRunJsScript(jsCode: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        System.loadLibrary("core_rust")
        System.loadLibrary("mc2d_bridge")

        nativeInitWorld()

        val jsContent = assets.open("scripts/world_rules.js").bufferedReader().use { it.readText() }
        nativeRunJsScript(jsContent)

        setContentView(GameView2D(this))
    }

    private inner class GameView2D(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tileSize = 48f
        private var lastFrameMs = SystemClock.uptimeMillis()

        // Estado del Joystick izquierdo
        private var joyPointerId = -1
        private var joyKnobOffsetX = 0f
        private val joyRadius = 110f

        // Estado del botón de salto derecho
        private val jumpBtnRect = RectF()

        // Hotbar (0 = Mano, 1 = Pasto, 2 = Tierra, 3 = Piedra, 4 = Madera)
        private val hotbarItems = listOf(0, 1, 2, 3, 4)
        private var selectedSlot = 4 // Madera seleccionada por defecto
        private val slotRects = Array(5) { RectF() }

        // Interacción con el mundo (toque para poner / mantener para romper)
        private var worldPointerId = -1
        private var miningBlockX = -1
        private var miningBlockY = -1
        private var miningStartMs = 0L
        private val breakDurationMs = 450L

        init {
            nativeSetHandBlock(hotbarItems[selectedSlot])
        }

        private fun getJoyCenterX(): Float = 170f
        private fun getJoyCenterY(): Float = height - 170f

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            jumpBtnRect.set(w - 250f, h - 250f, w - 70f, h - 70f)

            val slotSize = 84f
            val gap = 12f
            val totalW = hotbarItems.size * slotSize + (hotbarItems.size - 1) * gap
            val startX = (w - totalW) / 2f
            val topY = h - slotSize - 24f

            for (i in hotbarItems.indices) {
                val left = startX + i * (slotSize + gap)
                slotRects[i].set(left, topY, left + slotSize, topY + slotSize)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
            lastFrameMs = now

            // 1. Actualizar físicas en Rust
            nativeStepPhysics(dt)

            // 2. Comprobar si se completó el tiempo de mantener presionado para romper
            if (worldPointerId != -1 && miningBlockX >= 0 && miningBlockY >= 0) {
                if (now - miningStartMs >= breakDurationMs) {
                    nativeBreakBlock(miningBlockX, miningBlockY)
                    miningBlockX = -1
                    miningBlockY = -1
                }
            }

            // 3. Cámara centrada suavemente en el jugador
            val playerX = nativeGetPlayerX()
            val playerY = nativeGetPlayerY()
            val cameraX = (playerX * tileSize - width * 0.45f).coerceAtLeast(0f)
            val cameraY = (playerY * tileSize - height * 0.55f).coerceAtLeast(0f)

            // Cielo
            canvas.drawColor(Color.rgb(125, 200, 255))

            // 4. Dibujar bloques visibles
            val startCol = (cameraX / tileSize).toInt().coerceAtLeast(0)
            val endCol = startCol + (width / tileSize).toInt() + 2
            val startRow = (cameraY / tileSize).toInt().coerceAtLeast(0)
            val endRow = startRow + (height / tileSize).toInt() + 2

            for (y in startRow..endRow) {
                for (x in startCol..endCol) {
                    val block = nativeGetBlock(x, y)
                    if (block == 0) continue

                    paint.style = Paint.Style.FILL
                    paint.color = blockColor(block)
                    val left = x * tileSize - cameraX
                    val top = y * tileSize - cameraY
                    canvas.drawRect(left, top, left + tileSize, top + tileSize, paint)

                    // Borde sutil de bloque
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f
                    paint.color = Color.argb(45, 0, 0, 0)
                    canvas.drawRect(left, top, left + tileSize, top + tileSize, paint)
                }
            }

            // Indicador visual de minado mientras mantienes presionado
            if (worldPointerId != -1 && miningBlockX >= 0 && miningBlockY >= 0) {
                val progress = ((now - miningStartMs).toFloat() / breakDurationMs).coerceIn(0f, 1f)
                val left = miningBlockX * tileSize - cameraX
                val top = miningBlockY * tileSize - cameraY
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((160 * progress).toInt(), 255, 255, 255)
                val inset = (1f - progress) * (tileSize * 0.4f)
                canvas.drawRect(
                    left + inset,
                    top + inset,
                    left + tileSize - inset,
                    top + tileSize - inset,
                    paint
                )
            }

            // 5. Dibujar Jugador (0.7 x 1.7 bloques)
            val pLeft = playerX * tileSize - cameraX
            val pTop = playerY * tileSize - cameraY
            val pRight = pLeft + 0.7f * tileSize
            val pBottom = pTop + 1.7f * tileSize

            // Cuerpo (camisa azul)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(33, 150, 243)
            canvas.drawRect(pLeft, pTop + 0.45f * tileSize, pRight, pBottom, paint)
            // Cabeza
            paint.color = Color.rgb(255, 204, 153)
            canvas.drawRect(pLeft, pTop, pRight, pTop + 0.45f * tileSize, paint)

            // 6. Dibujar HUD: Joystick, Botón Saltar y Hotbar
            drawHud(canvas)

            // Bucle continuo de juego (~60 FPS)
            postInvalidateOnAnimation()
        }

        private fun drawHud(canvas: Canvas) {
            // Base Joystick
            val jx = getJoyCenterX()
            val jy = getJoyCenterY()
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(90, 30, 30, 30)
            canvas.drawCircle(jx, jy, joyRadius, paint)

            // Palanca móvil
            paint.color = Color.argb(190, 255, 255, 255)
            canvas.drawCircle(jx + joyKnobOffsetX, jy, 44f, paint)

            // Botón Saltar
            paint.color = Color.argb(120, 30, 30, 30)
            canvas.drawRoundRect(jumpBtnRect, 30f, 30f, paint)
            paint.color = Color.WHITE
            paint.textSize = 32f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("SALTAR", jumpBtnRect.centerX(), jumpBtnRect.centerY() + 12f, paint)

            // Hotbar inferior
            for (i in hotbarItems.indices) {
                val r = slotRects[i]
                paint.style = Paint.Style.FILL
                paint.color = if (i == selectedSlot) Color.argb(210, 255, 235, 59) else Color.argb(140, 40, 40, 40)
                canvas.drawRoundRect(r, 14f, 14f, paint)

                val item = hotbarItems[i]
                if (item != 0) {
                    paint.color = blockColor(item)
                    canvas.drawRect(r.left + 16f, r.top + 16f, r.right - 16f, r.bottom - 16f, paint)
                } else {
                    paint.color = Color.WHITE
                    paint.textSize = 22f
                    canvas.drawText("MANO", r.centerX(), r.centerY() + 8f, paint)
                }
            }
        }

        private fun blockColor(id: Int): Int = when (id) {
            1 -> Color.rgb(76, 175, 80)   // Pasto
            2 -> Color.rgb(121, 85, 72)   // Tierra
            3 -> Color.rgb(117, 117, 117) // Piedra
            4 -> Color.rgb(141, 110, 99)  // Madera (Tronco)
            else -> Color.MAGENTA
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val action = event.actionMasked
            val index = event.actionIndex
            val pointerId = event.getPointerId(index)
            val x = event.getX(index)
            val y = event.getY(index)

            when (action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    // 1. ¿Tocó la Hotbar?
                    for (i in slotRects.indices) {
                        if (slotRects[i].contains(x, y)) {
                            selectedSlot = i
                            nativeSetHandBlock(hotbarItems[i])
                            return true
                        }
                    }

                    // 2. ¿Tocó el botón de saltar?
                    if (jumpBtnRect.contains(x, y)) {
                        nativeJump()
                        return true
                    }

                    // 3. ¿Tocó cerca del Joystick?
                    val distJoy = hypot(x - getJoyCenterX(), y - getJoyCenterY())
                    if (joyPointerId == -1 && distJoy <= joyRadius * 1.4f) {
                        joyPointerId = pointerId
                        updateJoystick(x)
                        return true
                    }

                    // 4. Tocó el mundo (para poner bloque o empezar a romper)
                    if (worldPointerId == -1) {
                        worldPointerId = pointerId
                        handleWorldTouchDown(x, y)
                        return true
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until event.pointerCount) {
                        val pid = event.getPointerId(i)
                        val px = event.getX(i)
                        val py = event.getY(i)

                        if (pid == joyPointerId) {
                            updateJoystick(px)
                        } else if (pid == worldPointerId) {
                            // Si arrastras el dedo sobre otros bloques mientras mantienes presionado, cambia el bloque a minar
                            val (bx, by) = screenToWorldTile(px, py)
                            if (bx != miningBlockX || by != miningBlockY) {
                                if (nativeGetBlock(bx, by) != 0) {
                                    miningBlockX = bx
                                    miningBlockY = by
                                    miningStartMs = SystemClock.uptimeMillis()
                                } else {
                                    miningBlockX = -1
                                    miningBlockY = -1
                                }
                            }
                        }
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    if (pointerId == joyPointerId) {
                        joyPointerId = -1
                        joyKnobOffsetX = 0f
                        nativeSetMove(0f)
                    } else if (pointerId == worldPointerId) {
                        worldPointerId = -1
                        miningBlockX = -1
                        miningBlockY = -1
                    }
                }
            }
            return true
        }

        private fun updateJoystick(touchX: Float) {
            val rawDx = (touchX - getJoyCenterX()).coerceIn(-joyRadius, joyRadius)
            joyKnobOffsetX = rawDx
            val normalized = if (kotlin.math.abs(rawDx) < 15f) 0f else rawDx / joyRadius
            nativeSetMove(normalized)
        }

        private fun screenToWorldTile(screenX: Float, screenY: Float): Pair<Int, Int> {
            val playerX = nativeGetPlayerX()
            val playerY = nativeGetPlayerY()
            val cameraX = (playerX * tileSize - width * 0.45f).coerceAtLeast(0f)
            val cameraY = (playerY * tileSize - height * 0.55f).coerceAtLeast(0f)

            val wx = ((screenX + cameraX) / tileSize).toInt()
            val wy = ((screenY + cameraY) / tileSize).toInt()
            return Pair(wx, wy)
        }

        private fun handleWorldTouchDown(screenX: Float, screenY: Float) {
            val (bx, by) = screenToWorldTile(screenX, screenY)
            val existing = nativeGetBlock(bx, by)

            if (existing == 0) {
                // Espacio vacío: si tenemos un bloque en la mano y está junto a otro bloque (ej. arriba de un tronco), lo coloca
                nativePlaceBlock(bx, by)
                miningBlockX = -1
                miningBlockY = -1
            } else {
                // Hay un bloque: iniciar cuenta regresiva de mantener presionado para romperlo
                miningBlockX = bx
                miningBlockY = by
                miningStartMs = SystemClock.uptimeMillis()
            }
        }
    }

    companion object {
        init {
            System.loadLibrary("core_rust")
            System.loadLibrary("mc2d_bridge")
        }
    }
}
