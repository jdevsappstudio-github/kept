package com.jdevsappstudio.kept.feature.readmode

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.jdevsappstudio.kept.core.model.QueueCounts
import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.core.model.SaveStatus
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.data.ai.ModelDownload
import com.jdevsappstudio.kept.data.ai.ReadFailure
import com.jdevsappstudio.kept.data.capture.FakeSaveStore
import com.jdevsappstudio.kept.data.quota.CloudMeter
import com.jdevsappstudio.kept.data.quota.MeterView
import com.jdevsappstudio.kept.data.queue.PhoneTrouble
import com.jdevsappstudio.kept.data.queue.QueuePause
import com.jdevsappstudio.kept.data.queue.ReadModeSwitcher
import com.jdevsappstudio.kept.data.queue.ReadRoute
import com.jdevsappstudio.kept.data.queue.ReadRouting
import com.jdevsappstudio.kept.feature.home.HomeLine
import com.jdevsappstudio.kept.feature.home.HomeLines
import com.jdevsappstudio.kept.feature.library.FakeSettings
import com.jdevsappstudio.kept.feature.library.MainDispatcherExtension
import com.jdevsappstudio.kept.feature.library.keepActive
import com.jdevsappstudio.kept.feature.library.save
import com.jdevsappstudio.kept.feature.needlook.NeedLookRules
import com.jdevsappstudio.kept.feature.onboarding.OnboardingRules
import com.jdevsappstudio.kept.feature.onboarding.PhoneLine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

class ReadModeRoutingTest {

    private fun route(mode: ReadMode?, ready: Boolean, cloudHelp: Boolean, online: Boolean = true) =
        ReadRouting.route(deviceReady = ready, cloudHelp = cloudHelp, online = online, mode = mode)

    @Test
    fun `On this phone never falls back to the cloud, Cloud help on or not`() {
        assertThat(route(ReadMode.PHONE, ready = true, cloudHelp = false)).isEqualTo(ReadRoute.DEVICE)
        assertThat(route(ReadMode.PHONE, ready = false, cloudHelp = true)).isEqualTo(ReadRoute.PHONE_WAIT)
    }

    @Test
    fun `a cloud or by-hand pick is honoured on a phone with Nano`() {
        assertThat(route(ReadMode.CLOUD, ready = true, cloudHelp = false)).isEqualTo(ReadRoute.CLOUD)
        assertThat(route(ReadMode.CLOUD, ready = true, cloudHelp = false, online = false)).isEqualTo(ReadRoute.OFFLINE)
        assertThat(route(ReadMode.HAND, ready = true, cloudHelp = true)).isEqualTo(ReadRoute.BY_HAND)
    }

    @Test
    fun `with nothing picked the old routing stays`() {
        assertThat(route(null, ready = true, cloudHelp = false)).isEqualTo(ReadRoute.DEVICE)
        assertThat(route(null, ready = false, cloudHelp = false)).isEqualTo(ReadRoute.NEEDS_CONSENT)
        assertThat(route(null, ready = false, cloudHelp = true)).isEqualTo(ReadRoute.CLOUD)
    }
}

class PhoneTroubleTest {

    private val trouble = PhoneTrouble()

    @Test
    fun `no on-device model trips it at once`() {
        trouble.failed(1, ReadFailure.NO_MODEL)
        assertThat(trouble.failing.value).isTrue()
    }

    @Test
    fun `other failures need two in a row`() {
        trouble.failed(1, ReadFailure.BUSY)
        assertThat(trouble.failing.value).isFalse()
        trouble.failed(1, ReadFailure.BUSY)
        assertThat(trouble.failing.value).isTrue()
    }

    @Test
    fun `one odd screenshot never trips it, two different ones do`() {
        trouble.failed(1, ReadFailure.UNREADABLE)
        trouble.failed(1, ReadFailure.UNREADABLE)
        assertThat(trouble.failing.value).isFalse()
        trouble.failed(2, ReadFailure.BLOCKED)
        assertThat(trouble.failing.value).isTrue()
    }

    @Test
    fun `a read that works breaks the run`() {
        trouble.failed(1, ReadFailure.UNKNOWN)
        trouble.reset()
        trouble.failed(2, ReadFailure.UNKNOWN)
        assertThat(trouble.failing.value).isFalse()
    }

    @Test
    fun `a new batch starts clean only after trouble`() {
        trouble.failed(1, ReadFailure.UNKNOWN)
        assertThat(trouble.newBatch()).isFalse()
        trouble.failed(2, ReadFailure.UNKNOWN) // two one-save batches in a row still count
        assertThat(trouble.failing.value).isTrue()
        assertThat(trouble.newBatch()).isTrue()
        assertThat(trouble.failing.value).isFalse()
    }
}

class ReadModeSwitcherTest {

    private val settings = FakeSettings()
    private val store = FakeSaveStore()
    private var nudges = 0
    private val switcher = ReadModeSwitcher(settings, store) { nudges++ }

    @Test
    fun `picking the cloud is the consent and gives failed saves a fresh try`() = runTest {
        settings.cloudOfferDismissed.value = true
        switcher.choose(ReadMode.CLOUD)
        assertThat(settings.readMode.value).isEqualTo(ReadMode.CLOUD)
        assertThat(settings.cloudHelp.value).isTrue()
        assertThat(settings.cloudOfferDismissed.value).isFalse()
        assertThat(store.requeuedUnread).isEqualTo(1)
        assertThat(nudges).isEqualTo(1)
    }

    @Test
    fun `by hand turns Cloud help off and re-queues nothing`() = runTest {
        settings.setCloudHelp(true)
        switcher.choose(ReadMode.HAND)
        assertThat(settings.cloudHelp.value).isFalse()
        assertThat(store.requeuedUnread).isEqualTo(0)
    }

    @Test
    fun `keeping the same choice changes nothing`() = runTest {
        switcher.choose(ReadMode.PHONE)
        settings.setCloudHelp(true) // Ask's consent, later
        switcher.choose(ReadMode.PHONE)
        assertThat(settings.cloudHelp.value).isTrue()
        assertThat(nudges).isEqualTo(1)
    }

    @Test
    fun `Cloud help never changes how saves are read`() = runTest {
        switcher.choose(ReadMode.PHONE)
        settings.setCloudHelp(true)
        assertThat(settings.readMode.value).isEqualTo(ReadMode.PHONE)
    }
}

@ExtendWith(MainDispatcherExtension::class)
class ReadChoiceViewModelTest {

    private val settings = FakeSettings()
    private val switcher = ReadModeSwitcher(settings, FakeSaveStore())

    private fun vm(device: DeviceModelState) = ReadChoiceViewModel(settings, switcher, { device })

    @Test
    fun `a phone that can read here has On this phone preselected, and all three can be picked`() = runTest {
        val vm = vm(DeviceModelState.DOWNLOADING)
        keepActive(vm.state)
        assertThat(vm.state.value.selected).isEqualTo(ReadMode.PHONE)
        vm.onAction(ReadChoiceAction.OnPick(ReadMode.HAND))
        assertThat(vm.state.value.selected).isEqualTo(ReadMode.HAND)
        vm.onAction(ReadChoiceAction.OnPick(ReadMode.CLOUD))
        vm.onAction(ReadChoiceAction.OnContinue)
        assertThat(vm.events.first()).isEqualTo(ReadChoiceEvent.Done)
        assertThat(settings.readMode.value).isEqualTo(ReadMode.CLOUD)
    }

    @Test
    fun `without Nano nothing is preselected and On this phone explains itself`() = runTest {
        val vm = vm(DeviceModelState.UNAVAILABLE)
        keepActive(vm.state)
        assertThat(vm.state.value.selected).isNull()
        vm.onAction(ReadChoiceAction.OnContinue)
        assertThat(settings.readMode.value).isNull()
        vm.onAction(ReadChoiceAction.OnPick(ReadMode.PHONE))
        assertThat(vm.state.value.dialog).isEqualTo(ChoiceDialog.UNAVAILABLE)
        assertThat(vm.state.value.selected).isNull()
        vm.onAction(ReadChoiceAction.OnDialogChoose(ReadMode.HAND))
        assertThat(vm.events.first()).isEqualTo(ReadChoiceEvent.Done)
        assertThat(settings.readMode.value).isEqualTo(ReadMode.HAND)
    }

    @Test
    fun `a saved On this phone that stopped working is not shown as selected`() = runTest {
        settings.setReadMode(ReadMode.PHONE)
        val vm = vm(DeviceModelState.UNAVAILABLE)
        keepActive(vm.state)
        assertThat(vm.state.value.selected).isNull()
    }

    @Test
    fun `the cloud card says what is sent and today's limits`() {
        val reads = MeterView(CloudMeter.READS, used = 0, bonus = 0, limit = 100, perAd = 0)
        val answers = MeterView(CloudMeter.ANSWERS, used = 0, bonus = 0, limit = 20, perAd = 0)
        assertThat(ReadChoiceCopy.cloudBody(reads, answers))
            .isEqualTo("Your saves go to Google to be read. Free: 100 saves and 20 questions a day.")
        assertThat(ReadChoiceCopy.troubleBody(reads)).contains("go to Google")
    }
}

@ExtendWith(MainDispatcherExtension::class)
class PhoneTroubleViewModelTest {

    private val settings = FakeSettings()
    private val store = FakeSaveStore()
    private val trouble = PhoneTrouble()
    private var retries = 0
    private val vm by lazy { PhoneTroubleViewModel(
        trouble, settings, ReadModeSwitcher(settings, store), store, { retries++ },
    ) }

    @Test
    fun `the popup shows on trouble and Not now hides it without switching`() = runTest {
        keepActive(vm.state)
        trouble.unavailable()
        assertThat(vm.state.value.show).isTrue()
        vm.notNow()
        assertThat(vm.state.value.show).isFalse()
        assertThat(settings.readMode.value).isNull()
        assertThat(settings.cloudHelp.value).isFalse()
    }

    @Test
    fun `Switch to cloud changes the reading and clears the trouble`() = runTest {
        keepActive(vm.state)
        trouble.unavailable()
        vm.switchToCloud()
        assertThat(settings.readMode.value).isEqualTo(ReadMode.CLOUD)
        assertThat(trouble.failing.value).isFalse()
        assertThat(store.requeuedUnread).isEqualTo(1)
    }

    @Test
    fun `Try again re-queues and runs the queue, still on this phone`() = runTest {
        settings.setReadMode(ReadMode.PHONE)
        keepActive(vm.state)
        trouble.unavailable()
        vm.tryAgain()
        assertThat(store.requeuedUnread).isEqualTo(1)
        assertThat(retries).isEqualTo(1)
        assertThat(settings.readMode.value).isEqualTo(ReadMode.PHONE)
        assertThat(vm.state.value.show).isFalse()
    }
}

class ReadModeWordingTest {

    private val queued = save(1).copy(status = SaveStatus.QUEUED, readBy = null)

    @Test
    fun `by hand is worded as a choice, with Tag it by hand offered`() {
        assertThat(OnboardingRules.pendingLine(queued, DeviceModelState.AVAILABLE, QueuePause.BY_HAND, false, ReadMode.HAND))
            .contains("tag by hand")
        assertThat(OnboardingRules.canTagByHand(queued, DeviceModelState.AVAILABLE, QueuePause.BY_HAND)).isTrue()
        assertThat(HomeLines.waitReason(QueuePause.BY_HAND)).contains("tag by hand")
    }

    @Test
    fun `the home phone line follows the saved choice`() {
        val idle = ModelDownload()
        assertThat(OnboardingRules.phoneLine(DeviceModelState.AVAILABLE, idle, true, ReadMode.CLOUD)?.text)
            .isEqualTo("Reads with Gemini in the cloud.")
        assertThat(OnboardingRules.phoneLine(DeviceModelState.UNAVAILABLE, idle, true, ReadMode.PHONE)?.target)
            .isEqualTo(PhoneLine.Target.READ_CHOICE)
        assertThat(OnboardingRules.phoneLine(DeviceModelState.AVAILABLE, idle, false, ReadMode.PHONE)).isNull()
    }

    @Test
    fun `with a saved choice, Needs a look never offers a per-save cloud read`() {
        ReadMode.entries.forEach { mode ->
            assertThat(NeedLookRules.failCopy(ReadFailure.NO_MODEL.name, false, mode).readWithCloud).isFalse()
        }
        assertThat(NeedLookRules.failCopy(ReadFailure.UNKNOWN.name, false, ReadMode.HAND).canRetry).isFalse()
        assertThat(NeedLookRules.failCopy(ReadFailure.NO_MODEL.name, false).readWithCloud).isTrue()
    }

    @Test
    fun `Home keeps a line after Not now`() {
        val lines = HomeLines.lines(
            QueueCounts.EMPTY, null, ReadRoute.PHONE_WAIT, QueuePause.PHONE_WAIT, false, null, phoneFailed = true,
        )
        assertThat(lines).isEqualTo(listOf(HomeLine.PhoneFailed))
    }
}
