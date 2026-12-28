package com.example.newproject.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import java.io.Serializable

/**
 * 読んでいたノート。画面の保存値に置くので、開き直すのに要る値だけを持つ。
 *
 * **[vault] を必ず照合する。** 画面の保存値は、裏へ回ったときの古いものが後から戻ることがある
 * （Vault を替えた後にアプリが落ちた、など）。照合しないと、前の Vault のノートを今の Vault の中で開く。
 */
internal data class ReadingNote(val vault: String, val uri: String, val title: String) : Serializable {
    /** さがす・関連から開くときと同じ形。更新日時は持たないので、紙の地色は走査の結果から引く。 */
    fun asCandidate() = RelatedNote(title = title, ref = DocumentRef(uri), isWikilinked = false)
}

/** 読み込めているノート。読み込み中・失敗・ノートの無い画面では null。 */
internal fun readingNoteOf(state: NoteState, vault: String?): ReadingNote? =
    (state as? NoteState.Success)?.let { note -> vault?.let { ReadingNote(it, note.targetUri, note.title) } }

/**
 * 戻る操作で1つずつ取り消すこと。[Note] は別のノートを開いたこと、ほかは**ノートを替えても開いたまま残る画面の形**。
 * ノートを替えると終わるもの（並べ読み・片側の1画面・操作の帯・シート）は入れない。
 */
internal enum class ReaderStep {
    Note,
    Fullscreen,
    Spread,

    /** 机の右に出している目次。 */
    Contents,

    /** 冊子の「これを読む」で開いたノートの下に、冊子が残っている。 */
    Booklet
}

private fun openShapes(fullscreen: Boolean, spread: Boolean, contentsInPane: Boolean, bookletBelow: Boolean): Set<ReaderStep> = buildSet {
    if (fullscreen) add(ReaderStep.Fullscreen)
    if (spread) add(ReaderStep.Spread)
    if (contentsInPane) add(ReaderStep.Contents)
    if (bookletBelow) add(ReaderStep.Booklet)
}

/**
 * ノートの下に冊子が残っているか。[inStack] は今の画面の下に冊子があるか、[last] は前に見たときの答え。
 *
 * **ほかのタブにいる間は [last] のままにする。** タブを移ると冊子ごと裏へしまわれ、ノートのタブへ戻ると一緒に戻る。
 * 無いことにすると、さがすや関連から開いた後の戻る操作が、ノートより先に冊子へ戻る。
 * 冊子の画面から開くときは数えない — 戻る操作は、まず冊子の同じページへ戻す。
 */
internal fun bookletUnderNote(route: String?, inStack: Boolean, last: Boolean): Boolean = when (route) {
    "note", "note_fullscreen" -> inStack
    "booklet" -> false
    else -> last
}

/** 戻り先。別のノートを開く直前の、読んでいたノートと位置（→ features/note_return.md §6）。 */
internal data class NoteReturnPoint(
    val note: ReadingNote,
    val block: Int,
    val offset: Int,
    val endSpace: EndSpaceSnapshot
) : Serializable {
    /** 戻ったノートの始まり。読んでいた位置を、その位置を成り立たせていた余白ごと置く。 */
    fun asStart() = PendingNoteStart(note.uri, block, offset = offset, endSpace = endSpace)
}

/**
 * 1つ前のノートの入れ物と、戻る順（→ features/note_return.md §5.2）。
 *
 * - **戻り先は1つだけで、戻ったら空にする。** 残すと、戻る操作のたびに2冊を往復してアプリを離れられない
 * - **後からしたことを先に戻す。** した順を [steps] に並べ、いつも末尾から戻す。開いている形の種類だけを見比べない —
 *   閉じて開き直した形を、ノートを替える前から開いていたものと取り違える
 */
@Stable
internal class NoteReturn(point: NoteReturnPoint? = null, steps: List<ReaderStep> = emptyList()) {
    var point by mutableStateOf(point)
        private set

    /** まだ戻していないことを、した順に並べる。同じものは1つだけ。 */
    var steps by mutableStateOf(steps)
        private set

    /** 今開いている形が替わった。閉じた形は並びから除き、新しく開いた形は末尾へ足す。 */
    fun onShapes(open: Set<ReaderStep>) {
        steps = steps.filter { it == ReaderStep.Note || it in open } + open.filter { it !in steps }
    }

    /**
     * 別のノートを開く**直前に**呼ぶ。開いた後では、本文の一覧が新しいノートの始まりへ送られている。
     * [note] が null（読み込み中か失敗か、本文がまだ出ていない）なら、前の戻り先を残す。
     *
     * @return 控えたか。
     */
    fun leave(note: ReadingNote?, position: BodyPosition): Boolean {
        if (note == null) return false
        val list = position.listState
        point = NoteReturnPoint(note, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, position.endSpace.snapshot(list))
        steps = steps - ReaderStep.Note + ReaderStep.Note
        return true
    }

    /** 戻った・Vault を替えた。 */
    fun clear() {
        point = null
        steps = steps - ReaderStep.Note
    }

    /** 今の戻る操作で戻すこと。無ければ null で、アプリを離れる。**違う Vault の戻り先は無いものとして数える。** */
    fun next(vault: String?): ReaderStep? = steps.lastOrNull { it != ReaderStep.Note || (vault != null && point?.note?.vault == vault) }
}

/** ノートを開く経路と、戻る操作の受け手が使う口。 */
@Stable
internal class NoteReturnRoute(
    private val held: NoteReturn,
    private val vault: () -> String?,
    private val onKept: () -> Unit
) {
    /** 今の戻る操作でノートを戻すなら、その戻り先。戻さないなら null で、ほかの戻る操作に任せる。 */
    val point: NoteReturnPoint? get() = held.point?.takeIf { held.next(vault()) == ReaderStep.Note }

    /** 今の戻る操作で、ノートの下に残っている冊子へ戻るか。 */
    val bookletNext: Boolean get() = held.next(vault()) == ReaderStep.Booklet

    /**
     * **ノートを開く経路はすべて、開く直前にこれを通す。** [from] は、読んでいた本文の一覧の位置。
     * [bodyShown] は、本文の解析が届いて画面に出ているか。**読み込みが終わっても、届くまで本文は出ない。** 出ていないノートは誰も読んでいない。
     */
    fun leave(state: NoteState, bodyShown: Boolean, from: BodyPosition) {
        if (held.leave(readingNoteOf(state, vault()).takeIf { bodyShown }, from)) onKept()
    }

    fun clear() = held.clear()
}

/**
 * 1つ前のノートへ戻る口。**画面の保存値に置く** — Fold の開閉で画面が作り直されても、端末がアプリを終わらせた後でも残る。
 * [contentsInPane] は、机の右に目次を出しているか。[onKept] は、戻り先を控えるたびに呼ぶ — **続ける読書も一緒に替えないと、別の読書を続ける。**
 */
@Composable
internal fun rememberNoteReturn(
    navController: NavHostController,
    spread: Boolean,
    contentsInPane: Boolean,
    vault: () -> String?,
    onKept: () -> Unit
): NoteReturnRoute {
    val held = rememberSaveable(saver = NoteReturnSaver) { NoteReturn() }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val bookletInStack = remember(entry) { runCatching { navController.getBackStackEntry("booklet") }.isSuccess }
    var lastBookletBelow by rememberSaveable { mutableStateOf(false) }
    val bookletBelow = bookletUnderNote(route, bookletInStack, lastBookletBelow)
    SideEffect { lastBookletBelow = bookletBelow }
    // **行き先がまだ分からない間（画面を作り直した直後）は並べ替えない。** 全画面を閉じたと数えてしまう。
    if (route != null) {
        val open = openShapes(route == "note_fullscreen", spread, contentsInPane, bookletBelow)
        SideEffect { held.onShapes(open) }
    }
    val currentVault by rememberUpdatedState(vault)
    val currentOnKept by rememberUpdatedState(onKept)
    return remember(held) { NoteReturnRoute(held, vault = { currentVault() }, onKept = { currentOnKept() }) }
}

private val NoteReturnSaver = listSaver<NoteReturn, Any?>(
    save = { listOf(it.point, ArrayList(it.steps)) },
    restore = { (point, steps) -> NoteReturn(point as NoteReturnPoint?, (steps as List<*>).filterIsInstance<ReaderStep>()) }
)

/**
 * 端末がアプリを終わらせた後に開いたとき、読んでいたノートを出し直す（→ features/note_return.md §5.4）。
 *
 * - 目印は、**保存する時点の [state] から書く。** 開いたときに書いておくと、読み込みに失敗した後や Vault を替えた後に、出ていないノートが残る
 * - **位置は置き直さない。** 本文の一覧の位置も画面の保存値から戻り、本文が届くまで一覧は組まれないので縮められない
 */
@Composable
internal fun RestoreReadingNote(state: () -> NoteState, vault: () -> String?, restore: (ReadingNote) -> Unit) {
    val mark = rememberSaveable(
        saver = Saver<ReadingMark, ReadingNote>(save = { readingNoteOf(state(), vault()) }, restore = { ReadingMark(it) })
    ) { ReadingMark(null) }
    LaunchedEffect(Unit) { noteToRestore(mark.note, state(), vault())?.let(restore) }
}

/** 画面の保存値から受け取った、読んでいたノート。 */
private class ReadingMark(val note: ReadingNote?)

/**
 * 出し直すノート。出し直さないなら null。
 * **何も出ていないときだけ。** 回転や Fold の開閉ではノートが残っているので、読み直すと画面の状態が消える。
 * Vault を選び直した直後は、選んだ Vault のノートがもう読み込まれているか、Vault が違う。
 */
internal fun noteToRestore(mark: ReadingNote?, state: NoteState, vault: String?): ReadingNote? =
    mark?.takeIf { state is NoteState.Idle && it.vault == vault }
