package com.jdevsappstudio.kept.di

import com.jdevsappstudio.kept.BuildConfig
import com.jdevsappstudio.kept.data.ai.CardReader
import com.jdevsappstudio.kept.data.ai.FirebaseCardReader
import com.jdevsappstudio.kept.data.ai.ReadModelConfig
import com.jdevsappstudio.kept.data.ai.RemoteReadModelConfig
import com.jdevsappstudio.kept.data.db.KeptDatabase
import com.jdevsappstudio.kept.data.examples.ExampleSaves
import com.jdevsappstudio.kept.data.examples.RoomExampleSaves
import com.jdevsappstudio.kept.data.files.ImageLoader
import com.jdevsappstudio.kept.data.files.SaveFiles
import com.jdevsappstudio.kept.data.queue.NetworkStatus
import com.jdevsappstudio.kept.data.queue.ReadRouting
import com.jdevsappstudio.kept.data.settings.DataStoreSettingsStore
import com.jdevsappstudio.kept.data.settings.SettingsStore
import com.jdevsappstudio.kept.feature.share.ShareViewModel
import com.jdevsappstudio.kept.data.saves.RoomSaveDataSource
import com.jdevsappstudio.kept.data.saves.SaveLocalDataSource
import com.jdevsappstudio.kept.feature.spike.ReaderSpikeViewModel
import android.util.Log
import com.jdevsappstudio.kept.data.queue.BackgroundReads
import com.jdevsappstudio.kept.data.queue.CloudReadWorker
import com.jdevsappstudio.kept.data.queue.ReadNotifications
import com.jdevsappstudio.kept.data.queue.ReadQueue
import com.jdevsappstudio.kept.data.queue.WorkBackgroundReads
import org.koin.androidx.workmanager.dsl.worker
import com.jdevsappstudio.kept.feature.home.HomeViewModel
import com.jdevsappstudio.kept.feature.home.QueueView
import com.jdevsappstudio.kept.feature.needlook.NeedLookViewModel
import com.jdevsappstudio.kept.core.presentation.Snackbars
import com.jdevsappstudio.kept.feature.library.detail.SaveDetailViewModel
import com.jdevsappstudio.kept.feature.library.edit.EditSaveViewModel
import com.jdevsappstudio.kept.feature.library.list.SaveListViewModel
import com.jdevsappstudio.kept.feature.library.shelf.ShelfViewModel
import com.jdevsappstudio.kept.feature.library.shelves.ShelvesViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import java.io.File
import org.koin.core.module.dsl.viewModel
import com.jdevsappstudio.kept.data.ai.DeviceModelDownloads
import com.jdevsappstudio.kept.data.ai.DebugReadingFlags
import com.jdevsappstudio.kept.data.ai.PretendReadyReader
import com.jdevsappstudio.kept.data.ai.ModelDownload
import com.jdevsappstudio.kept.data.queue.ReadModeSwitcher
import com.jdevsappstudio.kept.feature.readmode.ReadChoiceViewModel
import com.jdevsappstudio.kept.feature.readmode.PhoneTroubleViewModel
import com.jdevsappstudio.kept.feature.home.homeReady
import com.jdevsappstudio.kept.feature.onboarding.ModelViewModel
import com.jdevsappstudio.kept.feature.onboarding.OnboardingGate
import com.jdevsappstudio.kept.feature.onboarding.OnboardingViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.core.qualifier.named
import org.koin.dsl.module
import com.jdevsappstudio.kept.data.library.LibraryLocalDataSource
import com.jdevsappstudio.kept.data.library.RoomLibraryDataSource
import com.jdevsappstudio.kept.data.search.RoomSearchDataSource
import com.jdevsappstudio.kept.data.search.SearchLocalDataSource
import com.jdevsappstudio.kept.feature.search.SearchViewModel
import com.jdevsappstudio.kept.data.library.CollectionsLocalDataSource
import com.jdevsappstudio.kept.data.library.RoomCollectionsDataSource
import com.jdevsappstudio.kept.feature.collections.CollectionNameViewModel
import com.jdevsappstudio.kept.feature.collections.CollectionViewModel

import com.jdevsappstudio.kept.data.capture.AndroidClipboard
import com.jdevsappstudio.kept.data.capture.ClipboardLinks
import com.jdevsappstudio.kept.data.capture.ImageCopier
import com.jdevsappstudio.kept.data.capture.Keeper
import com.jdevsappstudio.kept.data.capture.SaveFilesCopier
import com.jdevsappstudio.kept.feature.add.AddViewModel
import com.jdevsappstudio.kept.feature.add.HowToViewModel
import com.jdevsappstudio.kept.feature.add.ReadingViewModel
import com.jdevsappstudio.kept.feature.add.PickedImports
import com.jdevsappstudio.kept.data.ads.NoRewardedAds
import com.jdevsappstudio.kept.data.ads.RewardedAds
import com.jdevsappstudio.kept.data.config.FirebaseRemoteValues
import com.jdevsappstudio.kept.data.config.RemoteValues
import com.jdevsappstudio.kept.data.quota.CloudQuota
import com.jdevsappstudio.kept.data.quota.CloudMeter
import com.jdevsappstudio.kept.data.quota.DataStoreQuotaStore
import com.jdevsappstudio.kept.data.quota.QuotaLimitsSource
import com.jdevsappstudio.kept.data.quota.QuotaStore
import com.jdevsappstudio.kept.data.quota.RemoteQuotaLimits
import com.jdevsappstudio.kept.data.quota.SystemQuotaDay
import com.jdevsappstudio.kept.feature.quota.CloudOutViewModel

import com.jdevsappstudio.kept.data.ai.CloudAsker
import com.jdevsappstudio.kept.data.ai.FirebaseCloudAsker
import com.jdevsappstudio.kept.data.ai.FirebasePageFiller
import com.jdevsappstudio.kept.data.ai.PageFiller
import com.jdevsappstudio.kept.data.fill.CloudFillRepository
import com.jdevsappstudio.kept.data.fill.FillRepository
import com.jdevsappstudio.kept.data.ask.AskLocalDataSource
import com.jdevsappstudio.kept.data.ask.AskRepository
import com.jdevsappstudio.kept.data.ask.CloudAskRepository
import com.jdevsappstudio.kept.data.ask.RoomAskDataSource
import com.jdevsappstudio.kept.data.sent.RoomSentLogDataSource
import com.jdevsappstudio.kept.data.sent.SentLogLocalDataSource
import com.jdevsappstudio.kept.feature.ask.AskViewModel
import com.jdevsappstudio.kept.feature.sent.SentViewModel
import com.jdevsappstudio.kept.data.wipe.AndroidContentWiper
import com.jdevsappstudio.kept.data.wipe.ContentWiper
import com.jdevsappstudio.kept.feature.settings.PrivacyViewModel
import com.jdevsappstudio.kept.feature.settings.SettingsViewModel

val IMAGE_DISPATCHER = named("image")
val APP_SCOPE = named("appScope")

val appModule = module {
    // File copy + bitmap decode: at most 2 at once, caps memory (BUILD-SPEC §4).
    single(IMAGE_DISPATCHER) { Dispatchers.IO.limitedParallelism(2) }
    single { ImageLoader(androidContext(), get(IMAGE_DISPATCHER)) }
    single<RemoteValues> { FirebaseRemoteValues(firebaseConfigured = BuildConfig.HAS_FIREBASE) }
    single<ReadModelConfig> { RemoteReadModelConfig(get()) }
    single<QuotaStore> { DataStoreQuotaStore(androidContext()) }
    single<QuotaLimitsSource> { RemoteQuotaLimits(get()) }
    single { CloudQuota(get(), get(), SystemQuotaDay()) }
    // AdMob comes later; debug builds pay out at once so the bonus path can be checked on the phone.
    single<RewardedAds> { NoRewardedAds() } // H66: no ad in the MVP; InstantRewardedAds checks the ad path by hand
    single { DebugReadingFlags(androidContext()) }
    single<CardReader> {
        val real = FirebaseCardReader(firebaseConfigured = BuildConfig.HAS_FIREBASE, config = get())
        if (BuildConfig.DEBUG) PretendReadyReader(real, get()) else real
    }
    single { KeptDatabase.build(androidContext()) }
    single { get<KeptDatabase>().saveDao() }
    single<SaveLocalDataSource> { RoomSaveDataSource(get(), get(IMAGE_DISPATCHER)) }
    single { get<KeptDatabase>().libraryDao() }
    single<LibraryLocalDataSource> { RoomLibraryDataSource(get(), get(), get()) }
    single<CollectionsLocalDataSource> { RoomCollectionsDataSource(get(), get<KeptDatabase>().collectionDao()) }
    single<SearchLocalDataSource> { RoomSearchDataSource(get<KeptDatabase>().searchDao()) }
    single { SaveFiles(androidContext(), get(IMAGE_DISPATCHER)) }
    single<ExampleSaves> { RoomExampleSaves(androidContext(), get(), get(), get(IMAGE_DISPATCHER)) }
    single<SettingsStore> { DataStoreSettingsStore(androidContext()) }
    single { NetworkStatus(androidContext()) }
    single { ReadRouting(get(), get(), get()) }
    single<ImageCopier> { SaveFilesCopier(get()) }
    single { Keeper(get(), get()) }
    single<ClipboardLinks> { AndroidClipboard(androidContext()) }
    viewModel { ShareViewModel(get(), get(), get(), get()) }
    // App-scoped work (read queue). SupervisorJob: one failure never cancels the rest; the handler logs instead of crashing.
    single(APP_SCOPE) {
        CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> Log.e("Kept", "app scope", e) })
    }
    single { ReadNotifications(androidContext()) }
    single<BackgroundReads> { WorkBackgroundReads(androidContext(), get()) }
    single {
        val downloads = get<DeviceModelDownloads>()
        ReadQueue(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(APP_SCOPE),
            modelReady = downloads.state.map { it.phase == ModelDownload.Phase.DONE },
        )
    }
    single {
        // The queue is looked up when needed: it must not be built just because the choice screen opens.
        val saves = get<SaveLocalDataSource>()
        ReadModeSwitcher(get(), saves) { get<ReadQueue>().retry() }
    }
    viewModel {
        val quota = get<CloudQuota>()
        ReadChoiceViewModel(
            get(), get(), get<CardReader>()::deviceModelState,
            reads = quota.observe(CloudMeter.READS), answers = quota.observe(CloudMeter.ANSWERS),
        )
    }
    viewModel {
        val queue = get<ReadQueue>()
        PhoneTroubleViewModel(
            queue.phoneTrouble, get(), get(), get(), queue::retry, reads = get<CloudQuota>().observe(CloudMeter.READS),
        )
    }
    worker { params -> CloudReadWorker(androidContext(), params.get(), get(), get(), get()) }
    single { Snackbars(get(APP_SCOPE)) }
    single { PickedImports(get(), get(), get(APP_SCOPE)) }
    viewModel { AddViewModel(get(), get(), get(), get()) }
    viewModel {
        val queue = get<ReadQueue>()
        val settings = get<SettingsStore>()
        HomeViewModel(
            combine(get<SaveLocalDataSource>().observeCounts(), queue.route, queue.pause, ::QueueView), settings, get(), get(), get(),
            preferredTypes = settings.preferredTypes,
            ready = homeReady(settings, get<CardReader>()::deviceModelState, get()),
            reads = get<CloudQuota>().observe(CloudMeter.READS),
            examples = get(),
            holdReading = queue::hold,
            phoneFailing = queue.phoneTrouble.failing,
        )
    }
    // Onboarding (H70).
    single { DeviceModelDownloads(get(), get(APP_SCOPE)) }
    single {
        val saves = get<SaveLocalDataSource>()
        OnboardingGate(get()) { saves.observeCounts().first().let { it.pending + it.needsLook + it.read } > 0 }
    }
    viewModel {
        OnboardingViewModel(get(), get(), get(), get(), get<CardReader>()::deviceModelState, get<ReadQueue>().pause)
    }
    viewModel { ModelViewModel(get(), get<CardReader>()::deviceModelState) }
    viewModel {
        val queue = get<ReadQueue>()
        ReadingViewModel(
            get(), get(), combine(get<SaveLocalDataSource>().observeCounts(), queue.route, queue.pause, ::QueueView),
            get(), get<PickedImports>().progress, get(),
        )
    }
    viewModel {
        val queue = get<ReadQueue>()
        NeedLookViewModel(
            get(), combine(get<SaveLocalDataSource>().observeCounts(), queue.route, queue.pause, ::QueueView), get(), get(),
            reads = get<CloudQuota>().observe(CloudMeter.READS),
        )
    }
    viewModel { HowToViewModel() }
    viewModel { SaveListViewModel(get(), get(), get(), get()) }
    viewModel { SearchViewModel(get(), get<SaveLocalDataSource>().observeCounts(), get(), get(), get(), get(), get()) }
    viewModel { ShelfViewModel(get(), get(), get()) }
    viewModel { ShelvesViewModel(get()) }
    viewModel { SaveDetailViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { EditSaveViewModel(get(), get(), get(), get()) }
    viewModel { CollectionViewModel(get(), get(), get(), get(), get()) }
    viewModel { CollectionNameViewModel(get(), get()) }
    viewModel { CloudOutViewModel(get(), get(), get(), adsOn = get<RewardedAds>().available) }
    // Ask (H58) + the sent log behind every Cloud chip (k-sent).
    single<SentLogLocalDataSource> { RoomSentLogDataSource(get<KeptDatabase>().sentDao()) }
    single<AskLocalDataSource> { RoomAskDataSource(get<KeptDatabase>().askDao()) }
    single<CloudAsker> { FirebaseCloudAsker(BuildConfig.HAS_FIREBASE, RemoteReadModelConfig.forAsk(get())) }
    single<AskRepository> {
        val network = get<NetworkStatus>()
        CloudAskRepository(get(), get(), get(), get(), get(), network::isOnline, get(APP_SCOPE))
    }
    viewModel { AskViewModel(get(), get(), get(), get(), get(), get<NetworkStatus>().online, BuildConfig.VERSION_NAME) }
    viewModel { SentViewModel(get(), get()) }
    // Settings (H68, H69).
    single<ContentWiper> { AndroidContentWiper(androidContext(), get(), get(), get(), Dispatchers.IO) }
    viewModel { SettingsViewModel(get(), get<CardReader>()::deviceModelState) }
    viewModel {
        PrivacyViewModel(
            get(), get(), get(), get(), get(), get<SaveLocalDataSource>().observeCounts(), get<CardReader>()::deviceModelState,
        )
    }
    // Fill in with cloud (H59): URL context on a caption-only link, 1 answer.
    single<PageFiller> { FirebasePageFiller(BuildConfig.HAS_FIREBASE, RemoteReadModelConfig.forFill(get())) }
    single<FillRepository> {
        val network = get<NetworkStatus>()
        CloudFillRepository(get(), get(), get(), get(), get(), network::isOnline, get(APP_SCOPE))
    }
    viewModel { ReaderSpikeViewModel(get(), get()) { File(androidContext().filesDir, "spike") } }
}
