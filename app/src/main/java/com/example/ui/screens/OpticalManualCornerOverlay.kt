package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.OpticalOmrScannerEngine
import kotlin.math.hypot
import kotlin.math.min

/**
 * Otomatik köşe tespiti gölge/katlama/parmak nedeniyle zorlandığında veya öğretmen
 * köşeleri ince ayarlamak istediğinde kullanılan etkileşimli 4-köşe sürükleme ekranı.
 */
@Composable
fun OpticalManualCornerOverlay(
    bitmap: Bitmap,
    initialCorners: OpticalOmrScannerEngine.DetectedCorners?,
    onConfirmCorners: (OpticalOmrScannerEngine.DetectedCorners) -> Unit,
    onRetryScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
    val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)

    // Normalize (0..1) köşe koordinatları: 0=TL, 1=TR, 2=BL, 3=BR
    var tlNorm by remember(bitmap, initialCorners) {
        mutableStateOf(
            if (initialCorners != null) {
                Offset((initialCorners.topLeft.x / bmpW).coerceIn(0.02f, 0.98f), (initialCorners.topLeft.y / bmpH).coerceIn(0.02f, 0.98f))
            } else {
                Offset(0.12f, 0.12f)
            }
        )
    }
    var trNorm by remember(bitmap, initialCorners) {
        mutableStateOf(
            if (initialCorners != null) {
                Offset((initialCorners.topRight.x / bmpW).coerceIn(0.02f, 0.98f), (initialCorners.topRight.y / bmpH).coerceIn(0.02f, 0.98f))
            } else {
                Offset(0.88f, 0.12f)
            }
        )
    }
    var blNorm by remember(bitmap, initialCorners) {
        mutableStateOf(
            if (initialCorners != null) {
                Offset((initialCorners.bottomLeft.x / bmpW).coerceIn(0.02f, 0.98f), (initialCorners.bottomLeft.y / bmpH).coerceIn(0.02f, 0.98f))
            } else {
                Offset(0.12f, 0.88f)
            }
        )
    }
    var brNorm by remember(bitmap, initialCorners) {
        mutableStateOf(
            if (initialCorners != null) {
                Offset((initialCorners.bottomRight.x / bmpW).coerceIn(0.02f, 0.98f), (initialCorners.bottomRight.y / bmpH).coerceIn(0.02f, 0.98f))
            } else {
                Offset(0.88f, 0.88f)
            }
        )
    }
    var activeHandle by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090F1E))
            .testTag("optical_manual_corner_overlay")
    ) {
        // Üst Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "🎯 4 Köşe Hizalama Ayarı",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "4 renkli halkayı formun siyah köşe karelerinin ortasına sürükleyin",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }

        // Fotoğraf + Sürüklenebilir 4 Köşe Katmanı
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            val density = LocalDensity.current
            val boxW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val boxH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val fitScale = min(boxW / bmpW, boxH / bmpH)
            val imgW = bmpW * fitScale
            val imgH = bmpH * fitScale
            val imgLeft = (boxW - imgW) * 0.5f
            val imgTop = (boxH - imgH) * 0.5f

            fun normToScreen(n: Offset): Offset = Offset(imgLeft + n.x * imgW, imgTop + n.y * imgH)
            fun screenToNorm(s: Offset): Offset = Offset(
                ((s.x - imgLeft) / imgW).coerceIn(0.01f, 0.99f),
                ((s.y - imgTop) / imgH).coerceIn(0.01f, 0.99f)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(imgLeft, imgTop, imgW, imgH) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val pts = listOf(
                                    normToScreen(tlNorm),
                                    normToScreen(trNorm),
                                    normToScreen(blNorm),
                                    normToScreen(brNorm)
                                )
                                var bestIdx = -1
                                var bestDist = 140f
                                pts.forEachIndexed { idx, p ->
                                    val d = hypot(p.x - start.x, p.y - start.y)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestIdx = idx
                                    }
                                }
                                activeHandle = bestIdx
                            },
                            onDragEnd = { activeHandle = -1 },
                            onDragCancel = { activeHandle = -1 },
                            onDrag = { change, _ ->
                                if (activeHandle in 0..3) {
                                    change.consume()
                                    val nextNorm = screenToNorm(change.position)
                                    when (activeHandle) {
                                        0 -> tlNorm = nextNorm
                                        1 -> trNorm = nextNorm
                                        2 -> blNorm = nextNorm
                                        3 -> brNorm = nextNorm
                                    }
                                }
                            }
                        )
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Köşe ayarlama için optik form fotoğrafı",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pTl = normToScreen(tlNorm)
                    val pTr = normToScreen(trNorm)
                    val pBl = normToScreen(blNorm)
                    val pBr = normToScreen(brNorm)

                    val poly = Path().apply {
                        moveTo(pTl.x, pTl.y)
                        lineTo(pTr.x, pTr.y)
                        lineTo(pBr.x, pBr.y)
                        lineTo(pBl.x, pBl.y)
                        close()
                    }
                    drawPath(poly, color = Color(0x2810B981))
                    drawPath(poly, color = Color(0xFF10B981), style = Stroke(width = 3.dp.toPx()))

                    val handles = listOf(
                        pTl to Color(0xFF10B981),
                        pTr to Color(0xFF38BDF8),
                        pBl to Color(0xFFF59E0B),
                        pBr to Color(0xFFF43F5E)
                    )
                    handles.forEachIndexed { idx, (pt, color) ->
                        val isActive = idx == activeHandle
                        val outerR = if (isActive) 24.dp.toPx() else 18.dp.toPx()
                        val crossR = 9.dp.toPx()
                        drawCircle(color = color.copy(alpha = 0.28f), radius = outerR, center = pt)
                        drawCircle(color = color, radius = outerR, center = pt, style = Stroke(width = 3.dp.toPx()))
                        drawLine(Color.White, Offset(pt.x - crossR, pt.y), Offset(pt.x + crossR, pt.y), strokeWidth = 2.dp.toPx())
                        drawLine(Color.White, Offset(pt.x, pt.y - crossR), Offset(pt.x, pt.y + crossR), strokeWidth = 2.dp.toPx())
                    }
                }
            }
        }

        // Alt Aksiyon Çubuğu
        Surface(color = Color(0xFF0F172A)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRetryScan,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yeniden Tara", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        onConfirmCorners(
                            OpticalOmrScannerEngine.DetectedCorners(
                                topLeft = OpticalOmrScannerEngine.Point2F(tlNorm.x * bmpW, tlNorm.y * bmpH),
                                topRight = OpticalOmrScannerEngine.Point2F(trNorm.x * bmpW, trNorm.y * bmpH),
                                bottomLeft = OpticalOmrScannerEngine.Point2F(blNorm.x * bmpW, blNorm.y * bmpH),
                                bottomRight = OpticalOmrScannerEngine.Point2F(brNorm.x * bmpW, brNorm.y * bmpH),
                                confidence = 1f,
                                isAutoDetected = false,
                                sourceWidth = bitmap.width,
                                sourceHeight = bitmap.height
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 50.dp)
                        .testTag("optical_manual_corners_confirm_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bu Köşelerle Oku", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
            }
        }
    }
}
