package com.example.newproject

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.example.newproject.ai.AICoreClient
import com.example.newproject.ai.AiClient
import com.example.newproject.ai.GenerationRecordingAiClient
import com.google.mlkit.genai.common.internal.GenAiUtils
import com.example.newproject.data.AppPreferences
import com.example.newproject.data.CrystalMaterialPersistence
import com.example.newproject.data.CrystalPersistence
import com.example.newproject.data.CrystalStore
import com.example.newproject.data.FileCrystalMaterialStore
import com.example.newproject.data.KnowledgeIndexDatabase
import com.example.newproject.data.KnowledgeIndexStore
import com.example.newproject.data.RoomKnowledgeIndexStore
import com.example.newproject.data.SafCrystalDocumentGateway
import com.example.newproject.data.DistillPersistence
import com.example.newproject.data.DistillRecoveryStore
import com.example.newproject.data.DistillWriteRepository
import com.example.newproject.data.FileSummaryCache
import com.example.newproject.data.HistoryStore
import com.example.newproject.data.NoteFieldStore
import com.example.newproject.data.SharedNoteFieldStore
import com.example.newproject.data.NoteHistoryStore
import com.example.newproject.data.NoteRepository
import com.example.newproject.data.DeviceFolder
import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.MarginMemoDraftFiles
import com.example.newproject.data.ReadingTracePersistence
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.data.SafDistillDocumentGateway
import com.example.newproject.data.SafReadingTraceDocumentGateway
import com.example.newproject.data.SharedAppPreferences
import com.example.newproject.data.SafVaultBrowser
import com.example.newproject.data.VaultBrowser
import com.example.newproject.data.VaultLocation
import com.example.newproject.domain.RelatedNotesUseCase
import com.example.newproject.domain.SearchPickerUseCase
import com.example.newproject.domain.SummarizeUseCase
import com.example.newproject.domain.SummaryCache
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * [NoteViewModel] が使う依存の一式。
 *
 * 以前は ViewModel のプロパティ初期化子で直接 `new` していたため差し替え口が無く、
 * ViewModel を通るテストが1件も書けなかった。生成をここへ出したことで、
 * 組み立て（Android依存）と調停（純Kotlin）が別々に読めるようになる。
 *
 * DIライブラリは入れない。差し替えたいのは1クラスの依存だけで、
 * グラフを解決してもらう必要が無いため。
 */
internal class NoteViewModelDependencies(
    val preferences: AppPreferences,
    val history: HistoryStore,
    /** 分野の確定の永続。**テストでは注入しない**（保存しなくても機能は動く）。 */
    val noteFieldStore: NoteFieldStore? = null,
    /** 知識索引の置き場（端末内の DB、`noBackupFilesDir`）。**テストでは注入しない**（無ければ索引を作らない）。 */
    val knowledgeIndexStore: KnowledgeIndexStore? = null,
    val repository: NoteRepository,
    /** ノート一覧の走査の記録。**テストでは注入しない。** */
    val onNoteScanEvent: (NoteScanEvent) -> Unit = {},
    /**
     * さがす・冊子・痕跡の整理が使う Vault スコープの操作。`ContentResolver` と Vault ルートを束ねてあるので、
     * この2つを controller の引数から消せる（＝素のJVMテストで happy path を書ける）。
     */
    val vaultBrowser: VaultBrowser,
    val aiClient: AiClient,
    val summarizeUseCase: SummarizeUseCase,
    /**
     * 再会カードの前後の要約の保存。要約と同じ仕組みを**別の置き場**で持つ —
     * 同じ置き場にすると件数の上限を取り合い、要約の保存を追い出す（→ features/reunion_card.md 判断6）。
     */
    val reunionPassageCache: SummaryCache,
    val relatedNotesUseCase: RelatedNotesUseCase,
    val searchPickerUseCase: SearchPickerUseCase,
    val distillPersistence: DistillPersistence,
    val readingTracePersistence: ReadingTracePersistence,
    /** 置いたがまだ痕跡ファイルに無い余白メモの控え（端末内 `noBackupFilesDir`）。 */
    val heldMemoStore: HeldMemoStore,
    /** 余白メモの書きかけの控え（端末内 `noBackupFilesDir`）。 */
    val marginMemoDraftFiles: MarginMemoDraftFiles,
    /** 結晶の置き場（Vault 内 `_ReadingTraces/crystals/`）。 */
    val crystalPersistence: CrystalPersistence,
    /** 結晶の材料の控え（端末内 `noBackupFilesDir`）。Vault には書かない。 */
    val crystalMaterials: CrystalMaterialPersistence,
    /**
     * Vaultの現在地。ViewModel と痕跡のSAFゲートウェイが**同じ実体**を見る必要がある
     * （書き込み時点のVaultを引き直すため）。共有先をここで固定する。
     */
    val vaultLocation: VaultLocation,
    /**
     * ノート単位ジョブを載せるスコープ。null なら `viewModelScope` を使う。
     * 既定を null にしているのは、`viewModelScope` が ViewModel の生成後にしか
     * 参照できず、依存の組み立て時点では決められないため。
     */
    val scope: CoroutineScope? = null
) {
    companion object {
        /** 本番の組み立て。1つの [AiClient] を全機能で共有する（生成はその中でMutex直列化される）。 */
        fun default(application: Application): NoteViewModelDependencies {
            val prefs = application.getSharedPreferences(
                SharedAppPreferences.PREFS_NAME,
                Application.MODE_PRIVATE
            )
            // 恒久非対応かどうかはAICoreアプリの有無とバージョンでしか決められない
            // （`FeatureStatus.UNAVAILABLE` は対応端末でも返る）。
            val aiClient: AiClient = AICoreClient(
                isDeviceCapable = { GenAiUtils.isAiCoreCompatible(application) }
            )
            val vaultLocation = VaultLocation()
            val repository = NoteRepository()
            val deviceCopies = DeviceCopies.of(application.noBackupFilesDir)
            return NoteViewModelDependencies(
                preferences = SharedAppPreferences(prefs),
                history = NoteHistoryStore(prefs),
                noteFieldStore = SharedNoteFieldStore(prefs),
                knowledgeIndexStore = RoomKnowledgeIndexStore { KnowledgeIndexDatabase.open(application) },
                repository = repository,
                onNoteScanEvent = noteScanLog(application),
                vaultBrowser = SafVaultBrowser(
                    contentResolver = application.contentResolver,
                    repository = repository,
                    vaultUri = { vaultLocation.uri }
                ),
                aiClient = aiClient,
                summarizeUseCase = SummarizeUseCase(
                    summaryAiClient(application, aiClient),
                    cache = FileSummaryCache(
                        File(application.noBackupFilesDir, FileSummaryCache.DIRECTORY_NAME)
                    )
                ),
                reunionPassageCache = FileSummaryCache(
                    File(application.noBackupFilesDir, FileSummaryCache.REUNION_PASSAGE_DIRECTORY_NAME)
                ),
                relatedNotesUseCase = RelatedNotesUseCase(aiClient),
                searchPickerUseCase = SearchPickerUseCase(aiClient),
                distillPersistence = DistillWriteRepository(
                    gateway = SafDistillDocumentGateway(application.contentResolver),
                    recoveryStore = DistillRecoveryStore(application.noBackupFilesDir),
                    cacheDirectory = File(application.cacheDir, "distill")
                ),
                readingTracePersistence = ReadingTraceStore(
                    SafReadingTraceDocumentGateway(application.contentResolver) { vaultLocation.uri },
                    journal = deviceCopies.traceJournal
                ),
                heldMemoStore = deviceCopies.heldMemos,
                marginMemoDraftFiles = deviceCopies.memoDrafts,
                crystalPersistence = CrystalStore(
                    SafCrystalDocumentGateway(application.contentResolver) { vaultLocation.uri }
                ),
                crystalMaterials = FileCrystalMaterialStore(
                    File(application.noBackupFilesDir, FileCrystalMaterialStore.DIRECTORY_NAME)
                ),
                vaultLocation = vaultLocation
            )
        }

        /**
         * 要約に渡す [AiClient]。**Debug APK でだけ、要約の生成を呼ぶたびに logcat へ1行出す。**
         * 実機ケースは保存済みの要約が当たったかをこの行数で判定する（→ note_summary.md §10）。
         * 行には本文もタイトルも載せない。
         */
        private fun summaryAiClient(application: Application, aiClient: AiClient): AiClient {
            if (!isDebuggable(application)) return aiClient
            return GenerationRecordingAiClient(aiClient) {
                Log.i(SUMMARY_GENERATION_LOG_TAG, SUMMARY_GENERATION_LOG_MESSAGE)
            }
        }

        /**
         * **Debug APK でだけ、走査を始めたときと一覧を公開したときに logcat へ1行出す。**
         * 実機ケースは走査の本数と一覧の寿命をこの行で判定する（→ review/device_validation/explore.md）。
         * 行には Vault もノートも載せない。
         */
        private fun noteScanLog(application: Application): (NoteScanEvent) -> Unit {
            if (!isDebuggable(application)) return {}
            return { event -> Log.i(NOTE_SCAN_LOG_TAG, event.name.lowercase()) }
        }

        private fun isDebuggable(application: Application): Boolean =
            (application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        /** 実機ケース `docs/review/device_validation/explore.md` が読むタグ。 */
        const val NOTE_SCAN_LOG_TAG = "VigilithNoteScan"

        /** 実機ケース `docs/review/device_validation/note_summary.md` が数えるタグと本文。 */
        const val SUMMARY_GENERATION_LOG_TAG = "VigilithSummaryGen"
        const val SUMMARY_GENERATION_LOG_MESSAGE = "generate"
    }
}

/**
 * 余白メモを守る端末内の控えの一式。**プロセスに1組だけ作る。**
 *
 * 履歴から消してすぐ開き直すと、プロセスは同じまま [NoteViewModel] だけが作り直され、前の画面の最後の書き出しが
 * 次の画面の読み書きと重なる。それぞれが作ると錠も中身も別になり、置いたメモや直前に打った文字の控えを消し合う。
 */
private class DeviceCopies(directory: File) {
    val traceJournal = DeviceFolder(File(directory, ReadingTraceStore.JOURNAL_DIRECTORY_NAME))
    val heldMemos = HeldMemoStore(DeviceFolder(File(directory, HeldMemoStore.DIRECTORY_NAME)))
    val memoDrafts = MarginMemoDraftFiles(DeviceFolder(File(directory, MarginMemoDraftFiles.DIRECTORY_NAME)))

    companion object {
        private var shared: DeviceCopies? = null

        @Synchronized
        fun of(directory: File): DeviceCopies = shared ?: DeviceCopies(directory).also { shared = it }
    }
}
