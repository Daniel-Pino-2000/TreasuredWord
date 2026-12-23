package com.application.bibleapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * The test Main dispatcher for every test that builds a view model (#546). Pass each view model
 * through [track]: when the test ends, their jobs are cancelled and *waited for* before
 * `resetMain`.
 *
 * Cancelling alone wasn't enough. MockEngine answers on an IO thread, and with an unconfined Main
 * the view model's code then runs on that thread. A test could pass as soon as the state it waited
 * for appeared, while that thread was still inside the same coroutine, about to `launch` on
 * `viewModelScope` (`applyUsage` → `applyLimit`, the limit's reset timer). If `resetMain` came
 * first, that launch found no Main dispatcher ("Module with the Main dispatcher had failed to
 * initialize", `Looper.getMainLooper not mocked`), and runTest blamed whichever test ran next.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    private val viewModels = mutableListOf<ViewModel>()

    /** Registers [viewModel] so its jobs are stopped before Main is reset. */
    fun <T : ViewModel> track(viewModel: T): T = viewModel.also { viewModels += it }

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        try {
            // A job still running 5 s after its cancel is a hang in the code under test: fail
            // loudly here instead of leaving it to break a later test.
            runBlocking {
                withTimeout(5_000) {
                    viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
                }
            }
        } finally {
            viewModels.clear()
            Dispatchers.resetMain()
        }
    }
}
