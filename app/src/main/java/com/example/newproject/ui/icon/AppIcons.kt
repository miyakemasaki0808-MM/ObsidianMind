package com.example.newproject.ui.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

/**
 * 外殻の記号（→ docs/dev/system/ui_design_principles.md §0.5）。24×24 の枠に、同じ太さの単色の線で描く。
 * **端末の絵文字を画面の記号に使わない** — 端末ごとに絵が変わり、色も選べない。色は置く側の `Icon` の `tint` が決める。
 * 紙の上の記号（コールアウトの頭など）はここに置かない。紙面の部品が自分で持つ。
 */
internal object AppIcons {
    // -- タブ。選んでいるときは塗りの絵に替える --
    val Note: ImageVector by lazy {
        line("Note", NOTE_SHEET, "M13.9 3.7v2.9a1.6 1.6 0 0 0 1.6 1.6h3", "M8.8 12.4h6.4", "M8.8 16h3.8")
    }
    val NoteSelected: ImageVector by lazy {
        solid(
            "NoteSelected",
            "M7.75 2.7h6.6l5.2 5.2V18a3.3 3.3 0 0 1-3.3 3.3h-8.5a3.3 3.3 0 0 1-3.3-3.3V6a3.3 3.3 0 0 1 3.3-3.3z" +
                " M8.8 11.6h6.4a.8.8 0 0 1 0 1.6H8.8a.8.8 0 0 1 0-1.6z M8.8 15.2h3.8a.8.8 0 0 1 0 1.6H8.8a.8.8 0 0 1 0-1.6z"
        )
    }

    /** 開いた本。冊子（[Booklet]）と並ぶので、別の絵にする。 */
    val Spread: ImageVector by lazy {
        line(
            "Spread",
            "M12 6.5C10.3 5 7.6 4.5 4.5 4.5a1 1 0 0 0-1 1V17a1 1 0 0 0 1 1c3.1 0 5.8.5 7.5 2",
            "M12 6.5c1.7-1.5 4.4-2 7.5-2a1 1 0 0 1 1 1V17a1 1 0 0 1-1 1c-3.1 0-5.8.5-7.5 2",
            "M12 6.5V20"
        )
    }
    val SpreadSelected: ImageVector by lazy {
        solid(
            "SpreadSelected",
            "M11.2 6C9.3 4.4 6.8 3.7 4.5 3.7a1.8 1.8 0 0 0-1.8 1.8V17a1.8 1.8 0 0 0 1.8 1.8c2.7 0 5 .4 6.7 1.8z" +
                " M12.8 6c1.9-1.6 4.4-2.3 6.7-2.3a1.8 1.8 0 0 1 1.8 1.8V17a1.8 1.8 0 0 1-1.8 1.8c-2.7 0-5 .4-6.7 1.8z"
        )
    }

    val Search: ImageVector by lazy { line("Search", SEARCH_LENS, SEARCH_HANDLE) }
    val SearchSelected: ImageVector by lazy { line("SearchSelected", SEARCH_LENS, SEARCH_HANDLE, width = SELECTED_LINE_WIDTH) }

    val Related: ImageVector by lazy { line("Related", LINK_LEFT, LINK_RIGHT, LINK_BAR, rotate = -45f) }
    val RelatedSelected: ImageVector by lazy {
        line("RelatedSelected", LINK_LEFT, LINK_RIGHT, LINK_BAR, rotate = -45f, width = SELECTED_LINE_WIDTH)
    }

    val Ai: ImageVector by lazy { line("Ai", SPARK_LARGE, SPARK_SMALL) }
    val AiSelected: ImageVector by lazy { line("AiSelected", SPARK_LARGE, SPARK_SMALL, filled = true) }

    val Options: ImageVector by lazy {
        line("Options", "M10.27 5.74 L10.55 3.52 L13.45 3.52 L13.73 5.74 L15.2 6.34 L16.96 4.98 L19.02 7.04 L17.66 8.8 L18.26 10.27 L20.48 10.55 L20.48 13.45 L18.26 13.73 L17.66 15.2 L19.02 16.96 L16.96 19.02 L15.2 17.66 L13.73 18.26 L13.45 20.48 L10.55 20.48 L10.27 18.26 L8.8 17.66 L7.04 19.02 L4.98 16.96 L6.34 15.2 L5.74 13.73 L3.52 13.45 L3.52 10.55 L5.74 10.27 L6.34 8.8 L4.98 7.04 L7.04 4.98 L8.8 6.34z", "M12 9.3a2.7 2.7 0 1 1 0 5.4a2.7 2.7 0 1 1 0-5.4z")
    }
    val OptionsSelected: ImageVector by lazy {
        solid("OptionsSelected", "M10.05 4.96 L10.41 2.74 L13.59 2.74 L13.95 4.96 L15.6 5.65 L17.43 4.32 L19.68 6.57 L18.35 8.4 L19.04 10.05 L21.26 10.41 L21.26 13.59 L19.04 13.95 L18.35 15.6 L19.68 17.43 L17.43 19.68 L15.6 18.35 L13.95 19.04 L13.59 21.26 L10.41 21.26 L10.05 19.04 L8.4 18.35 L6.57 19.68 L4.32 17.43 L5.65 15.6 L4.96 13.95 L2.74 13.59 L2.74 10.41 L4.96 10.05 L5.65 8.4 L4.32 6.57 L6.57 4.32 L8.4 5.65z M12 9.1a2.9 2.9 0 1 1 0 5.8a2.9 2.9 0 1 1 0-5.8z")
    }

    // -- 見出しと操作 --
    /** 重ねた本。10枚の束の冊子。 */
    val Booklet: ImageVector by lazy {
        line(
            "Booklet",
            "M6.1 3.8h11.4V8H6.1a2.1 2.1 0 0 1 0-4.2z",
            "M17.9 9.9H6.5v4.2h11.4a2.1 2.1 0 0 0 0-4.2z",
            "M6.1 16h11.4v4.2H6.1a2.1 2.1 0 0 1 0-4.2z"
        )
    }
    val Memo: ImageVector by lazy {
        line("Memo", "M4.5 19.5l1-4.3L16.1 4.6a1.8 1.8 0 0 1 2.5 0l.8.8a1.8 1.8 0 0 1 0 2.5L8.8 18.5z", "M13.9 6.8l3.3 3.3")
    }
    val Fullscreen: ImageVector by lazy {
        line(
            "Fullscreen",
            "M4 9V6a2 2 0 0 1 2-2h3", "M15 4h3a2 2 0 0 1 2 2v3", "M20 15v3a2 2 0 0 1-2 2h-3", "M9 20H6a2 2 0 0 1-2-2v-3"
        )
    }
    val Close: ImageVector by lazy { line("Close", "M6.2 6.2l11.6 11.6", "M17.8 6.2L6.2 17.8") }
    val Back: ImageVector by lazy { line("Back", "M14.8 5.2L8 12l6.8 6.8") }
    val ChevronDown: ImageVector by lazy { line("ChevronDown", "M5.2 9L12 15.8 18.8 9") }
    val ChevronUp: ImageVector by lazy { line("ChevronUp", "M5.2 15.4L12 8.6l6.8 6.8") }
    val ChevronRight: ImageVector by lazy { line("ChevronRight", "M9.2 5.2L16 12l-6.8 6.8") }
    val Quote: ImageVector by lazy {
        line(
            "Quote",
            "M10.2 6.8C7.2 8 5.4 10.2 5.4 13.6", "M5.4 14.4a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0-4.6 0z",
            "M18.6 6.8C15.6 8 13.8 10.2 13.8 13.6", "M13.8 14.4a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0-4.6 0z"
        )
    }

    // -- 全節の要約のボタンの状態 --
    val Summary: ImageVector by lazy {
        line(
            "Summary",
            "M6 4.5h12A2.5 2.5 0 0 1 20.5 7v7.5A2.5 2.5 0 0 1 18 17h-6.3l-4.2 3.4V17H6a2.5 2.5 0 0 1-2.5-2.5V7A2.5 2.5 0 0 1 6 4.5z",
            "M8 9.2h8", "M8 12.6h4.6"
        )
    }
    val Working: ImageVector by lazy {
        line(
            "Working",
            "M6.5 3.8h11", "M6.5 20.2h11",
            "M8 3.8v3.4c0 2 4 2.9 4 4.8s-4 2.8-4 4.8v3.4", "M16 3.8v3.4c0 2-4 2.9-4 4.8s4 2.8 4 4.8v3.4"
        )
    }
    val Check: ImageVector by lazy { line("Check", CHECK_PATH) }

    /** 塗った丸の中に小さく置くチェック（→ RoundCheck）。[Check] の線のままでは、縮めると細くなって見えない。 */
    val CheckMark: ImageVector by lazy { line("CheckMark", CHECK_PATH, width = SELECTED_LINE_WIDTH) }
    val Alert: ImageVector by lazy { line("Alert", "M12 5v8.6", "M12 18.4v.1", width = SELECTED_LINE_WIDTH) }
    val More: ImageVector by lazy { line("More", "M6 12h.1", "M12 12h.1", "M18 12h.1", width = SELECTED_LINE_WIDTH) }

    // -- 設定の行 --
    val Folder: ImageVector by lazy {
        line(
            "Folder",
            "M3.5 7.5a2 2 0 0 1 2-2h3.5a2 2 0 0 1 1.5.7l1.2 1.4h6.8a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"
        )
    }
    val Drawers: ImageVector by lazy {
        line(
            "Drawers",
            "M5.7 4h12.6A1.7 1.7 0 0 1 20 5.7v2.8a1.7 1.7 0 0 1-1.7 1.7H5.7A1.7 1.7 0 0 1 4 8.5V5.7A1.7 1.7 0 0 1 5.7 4z",
            "M5.7 13.8h12.6a1.7 1.7 0 0 1 1.7 1.7v2.8a1.7 1.7 0 0 1-1.7 1.7H5.7A1.7 1.7 0 0 1 4 18.3v-2.8a1.7 1.7 0 0 1 1.7-1.7z",
            "M10.2 7.1h3.6", "M10.2 16.9h3.6"
        )
    }
    val Moon: ImageVector by lazy { line("Moon", "M19.8 14.4A8.2 8.2 0 1 1 9.6 4.2a7.4 7.4 0 0 0 10.2 10.2z") }
    val Sun: ImageVector by lazy {
        line(
            "Sun",
            "M12 8.1a3.9 3.9 0 1 1 0 7.8a3.9 3.9 0 1 1 0-7.8z",
            "M18.9 12L20.9 12 M16.88 16.88L18.29 18.29 M12 18.9L12 20.9 M7.12 16.88L5.71 18.29",
            "M5.1 12L3.1 12 M7.12 7.12L5.71 5.71 M12 5.1L12 3.1 M16.88 7.12L18.29 5.71"
        )
    }
    val Paper: ImageVector by lazy {
        line(
            "Paper",
            "M6.9 3.5h10.2a1.8 1.8 0 0 1 1.8 1.8v9l-5.6 6.2H6.9a1.8 1.8 0 0 1-1.8-1.8V5.3a1.8 1.8 0 0 1 1.8-1.8z",
            "M18.6 14.3h-3.7a1.6 1.6 0 0 0-1.6 1.6v4.3"
        )
    }
    val Accent: ImageVector by lazy { line("Accent", "M12 3.6c3.1 3.4 6 6.6 6 10.4a6 6 0 0 1-12 0c0-3.8 2.9-7 6-10.4z") }
    /** 取り消せない削除。閉じる・外すの [Close] と分ける。 */
    val Trash: ImageVector by lazy {
        line(
            "Trash",
            "M4.8 6.9h14.4", "M9.3 6.6V5.2a1.5 1.5 0 0 1 1.5-1.5h2.4a1.5 1.5 0 0 1 1.5 1.5v1.4",
            "M6.6 7.1l.8 11.5a1.9 1.9 0 0 0 1.9 1.8h5.4a1.9 1.9 0 0 0 1.9-1.8l.8-11.5", "M10.2 10.8v5.8 M13.8 10.8v5.8"
        )
    }
    val Sweep: ImageVector by lazy {
        line(
            "Sweep",
            "M19.8 4.2l-6.3 6.3", "M10.2 8.8l5 5",
            "M10.2 8.8c-1.9 1.9-4 3-6.6 3.5c1.2 3.9 4.2 6.9 8.1 8.1c.5-2.6 1.6-4.7 3.5-6.6", "M7.6 17.2l2.3-2.6"
        )
    }
}

private const val NOTE_SHEET = "M7.75 3.5H14l4.75 4.75V18a2.5 2.5 0 0 1-2.5 2.5h-8.5a2.5 2.5 0 0 1-2.5-2.5V6a2.5 2.5 0 0 1 2.5-2.5z"
private const val SEARCH_LENS = "M10.5 4a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13z"
private const val SEARCH_HANDLE = "M15.3 15.3L20 20"
private const val LINK_LEFT = "M10.3 7.8H7.2a4.2 4.2 0 0 0 0 8.4h3.1"
private const val LINK_RIGHT = "M13.7 7.8h3.1a4.2 4.2 0 0 1 0 8.4h-3.1"
private const val LINK_BAR = "M8.6 12h6.8"
private const val SPARK_LARGE = "M10.3 3.6c.6 4.4 2.8 6.6 7.2 7.2c-4.4.6-6.6 2.8-7.2 7.2c-.6-4.4-2.8-6.6-7.2-7.2c4.4-.6 6.6-2.8 7.2-7.2z"
private const val SPARK_SMALL = "M18.3 15c.3 1.9 1.1 2.7 3 3c-1.9.3-2.7 1.1-3 3c-.3-1.9-1.1-2.7-3-3c1.9-.3 2.7-1.1 3-3z"

/** 線の太さ。24の枠での値で、置く大きさに合わせて太さも縮む。 */
private const val LINE_WIDTH = 1.6f

/** 塗ると形が変わる絵（虫眼鏡・リンク）と、点だけの絵は線を太くする。 */
private const val SELECTED_LINE_WIDTH = 2.4f
private const val CHECK_PATH = "M5 12.6l4.6 4.6L19 7.8"

private fun line(name: String, vararg paths: String, width: Float = LINE_WIDTH, rotate: Float = 0f, filled: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        group(rotate = rotate, pivotX = 12f, pivotY = 12f) {
            paths.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    fill = if (filled) SolidColor(Color.Black) else null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }
    }.build()

/** 塗りの絵。重なった所は抜く（書類の行・歯車の穴）。 */
private fun solid(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(path),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black)
    ).build()
