package com.dokandar.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Line icons from the Dokandar design (24 grid, 1.9 stroke, round ends).
 * Tint them with Icon(tint = …); never use a hex colour.
 */
object DkIcons {
    val Khata by lazy { icon("Khata", "M5 4h11a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3zM5 17a3 3 0 0 1 3-3h11M9 8h6") }
    val Cashbox by lazy {
        icon("Cashbox", "M3 8h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM3 8l13-4v4M16.5 14h1.5")
    }
    val Stock by lazy { icon("Stock", "M12 3l8 4.5v9L12 21l-8-4.5v-9zM4 7.5l8 4.5 8-4.5M12 12v9") }
    val Menu by lazy { icon("Menu", "M4 6h16M4 12h16M4 18h16") }
    val Shop by lazy { icon("Shop", "M3 9l1.5-5h15L21 9M3 9v11h18V9M3 9h18M9 20v-6h6v6") }
    val Eye by lazy {
        icon("Eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z")
    }
    val EyeOff by lazy {
        icon("EyeOff", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM4 4l16 16")
    }
    val Search by lazy { icon("Search", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM21 21l-5-5") }
    val Plus by lazy { icon("Plus", "M12 5v14M5 12h14", stroke = 2.2f) }
    val Sort by lazy { icon("Sort", "M7 4v16M3 8l4-4 4 4M17 20V4M13 16l4 4 4-4") }
    val Calendar by lazy { icon("Calendar", "M4 6h16v14H4zM4 10h16M8 3v4M16 3v4") }
    val ArrowUp by lazy { icon("ArrowUp", "M12 19V5M6 11l6-6 6 6", stroke = 2.2f) }
    val ArrowDown by lazy { icon("ArrowDown", "M12 5v14M6 13l6 6 6-6", stroke = 2.2f) }
    val Check by lazy { icon("Check", "M5 12l5 5 9-10", stroke = 2.4f) }
    val Bulb by lazy {
        icon("Bulb", "M9 18h6M10 21h4M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2.1h5c0-.9.4-1.6 1-2.1A6 6 0 0 0 12 3z")
    }
    val Back by lazy { icon("Back", "M19 12H5M11 6l-6 6 6 6") }
    val CloudUpload by lazy {
        icon("CloudUpload", "M7 18a5 5 0 0 1-.6-10A6 6 0 0 1 18 9a4.5 4.5 0 0 1-.5 9M12 12v8M9 15l3-3 3 3")
    }
    val Lock by lazy { icon("Lock", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3") }
    val Close by lazy { icon("Close", "M6 6l12 12M18 6L6 18") }
    val Contacts by lazy {
        icon(
            "Contacts",
            "M5 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5zM12 11a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5zM8 16a4 4 0 0 1 8 0M21 7v2M21 13v2",
        )
    }
    val Camera by lazy {
        icon("Camera", "M4 8h3l2-3h6l2 3h3v11H4zM12 16.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z")
    }
    val Edit by lazy { icon("Edit", "M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4") }
    val Phone by lazy {
        icon("Phone", "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z")
    }
    val Chat by lazy {
        icon(
            "Chat",
            "M4 20l1.3-4A8 8 0 1 1 8 18.7zM9 9.5c0 3 2.5 5.5 5.5 5.5l1-1.5-2-1-1 .8a4 4 0 0 1-1.8-1.8l.8-1-1-2z",
        )
    }
    val Bell by lazy { icon("Bell", "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20a2 2 0 0 0 4 0") }
    val More by lazy { icon("More", "M12 5h.01M12 12h.01M12 19h.01", stroke = 3.6f) }
    val Document by lazy { icon("Document", "M6 3h9l4 4v14H6zM14 3v5h5M9 13h7M9 17h5") }
    val Delete by lazy { icon("Delete", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13") }
    val ArrowRight by lazy { icon("ArrowRight", "M5 12h14M13 6l6 6-6 6", stroke = 2f) }
    val ChevronLeft by lazy { icon("ChevronLeft", "M15 6l-6 6 6 6") }
    val ChevronRight by lazy { icon("ChevronRight", "M9 6l6 6-6 6") }
    val Info by lazy { icon("Info", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 11v6M12 7.5v.01") }
    val Backspace by lazy { icon("Backspace", "M9 5h11v14H9l-6-7zM12 9l6 6M18 9l-6 6") }
    val Image by lazy { icon("Image", "M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15.5 9.5h.01") }
    val Sms by lazy { icon("Sms", "M4 5h16v11H9l-5 4zM8 10h8") }
    val Share by lazy {
        icon(
            "Share",
            "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6z" +
                " M8.6 13.5l6.8 4M15.4 6.5l-6.8 4",
        )
    }
    val Warning by lazy { icon("Warning", "M12 3l10 18H2zM12 10v5M12 18v.5") }

    private fun icon(name: String, path: String, stroke: Float = 1.9f): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = stroke,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
