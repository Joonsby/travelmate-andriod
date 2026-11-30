package com.joonsby.travelmate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Material 에 없는 iOS 아이콘 (SF Symbols 와 같은 뜻의 모양) */
object TMIcons {
    /** 방장 왕관 (crown.fill) */
    val Crown: ImageVector by lazy { crown(filled = true) }

    /** 테두리만 있는 왕관 (crown) — 메뉴용 */
    val CrownOutline: ImageVector by lazy { crown(filled = false) }

    /** Apple 로고 (로그인 계정 표시) */
    val Apple: ImageVector by lazy {
        ImageVector.Builder("Apple", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                androidx.compose.ui.graphics.vector.PathParser().parsePathString(
                    "M16.4 12.6c0-2.3 1.9-3.4 2-3.5-1.1-1.6-2.8-1.8-3.4-1.8-1.4-.1-2.8.9-3.5.9-.7 0-1.8-.8-3-.8-1.5 0-3 .9-3.8 2.3-1.6 2.8-.4 7 1.2 9.3.8 1.1 1.7 2.4 2.9 2.3 1.2 0 1.6-.7 3-.7s1.8.7 3 .7c1.3 0 2.1-1.1 2.8-2.3.9-1.3 1.3-2.6 1.3-2.6s-2.5-1-2.5-3.8zM14.1 5.8c.6-.8 1.1-1.9 1-3-.9 0-2.1.6-2.7 1.4-.6.7-1.1 1.8-1 2.9 1 .1 2.1-.5 2.7-1.3z",
                ).toNodes(),
                fill = SolidColor(Color.Black),
            )
        }.build()
    }

    /** 고정 해제 (pin.slash) — 압정에 사선 */
    val PinSlash: ImageVector by lazy {
        ImageVector.Builder("PinSlash", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                // 압정 머리·몸통
                moveTo(9f, 3.5f); lineTo(15f, 3.5f); lineTo(14.2f, 5f); lineTo(14.6f, 10.4f)
                lineTo(17.2f, 13.6f); lineTo(6.8f, 13.6f); lineTo(9.4f, 10.4f); lineTo(9.8f, 5f); close()
                // 바늘
                moveTo(11.3f, 13.6f); lineTo(12.7f, 13.6f); lineTo(12.3f, 20.5f); lineTo(11.7f, 20.5f); close()
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round) {
                moveTo(4f, 4f); lineTo(20f, 20f)
            }
        }.build()
    }

    private fun PathBuilder.crownBody() {
        moveTo(3.2f, 7.6f)
        lineTo(7.6f, 11.4f)
        lineTo(12f, 5.2f)
        lineTo(16.4f, 11.4f)
        lineTo(20.8f, 7.6f)
        lineTo(19.2f, 17f)
        lineTo(4.8f, 17f)
        close()
    }

    private fun crown(filled: Boolean) = ImageVector.Builder(
        name = if (filled) "Crown" else "CrownOutline",
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).apply {
        if (filled) {
            path(fill = SolidColor(Color.Black)) { crownBody() }
            // 받침 띠
            path(fill = SolidColor(Color.Black)) {
                moveTo(5.2f, 18.4f); lineTo(18.8f, 18.4f); lineTo(18.8f, 20f); lineTo(5.2f, 20f); close()
            }
        } else {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f, strokeLineJoin = StrokeJoin.Round) { crownBody() }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f) { moveTo(5.4f, 19.6f); lineTo(18.6f, 19.6f) }
        }
        // 꼭짓점 구슬
        listOf(3.2f to 7.6f, 12f to 5.2f, 20.8f to 7.6f).forEach { (x, y) ->
            path(fill = SolidColor(Color.Black)) {
                moveTo(x - 1.3f, y)
                arcToRelative(1.3f, 1.3f, 0f, true, true, 2.6f, 0f)
                arcToRelative(1.3f, 1.3f, 0f, true, true, -2.6f, 0f)
                close()
            }
        }
    }.build()
}
