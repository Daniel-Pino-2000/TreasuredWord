package com.application.bibleapp.screens

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.application.bibleapp.R
import com.application.bibleapp.data.model.AiConversation
import com.application.bibleapp.data.model.AiMessage
import com.application.bibleapp.data.model.AiQuestionPassage
import com.application.bibleapp.data.model.AiRole
import com.application.bibleapp.data.remote.AiAskResult
import com.application.bibleapp.data.remote.AiHelperApi
import com.application.bibleapp.data.repository.AiConversationStore
import com.application.bibleapp.data.repository.AiHelperRepository
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.viewmodel.AskSettings
import com.application.bibleapp.viewmodel.AskViewModel
import com.application.bibleapp.viewmodel.RemainingToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The X on the attached passage's chip (#468): tapping it takes the passage off, in portrait and
 * in landscape (where the chip sits beside the field, #210), and it stays off when the
 * conversation is reopened. Nothing here reaches the network: no question is sent.
 */
@RunWith(AndroidJUnit4::class)
class AskPassageChipTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Public-domain KJV text: licensed Scripture never goes in this repo.
    private val passage = AiQuestionPassage("John 13:35 (KJV)", "JHN 13:35", "By this shall all men know that ye are my disciples")
    private val removeLabel get() = context.getString(R.string.ai_passage_remove, passage.label)

    private class FakeStore : AiConversationStore {
        val conversations = mutableListOf<AiConversation>()
        val messages = mutableListOf<AiMessage>()

        override suspend fun createConversation(title: String) =
            AiConversation(conversations.size + 1L, title, "t", "t").also { conversations += it }

        override suspend fun addMessage(
            conversationId: Long, role: AiRole, content: String, crisis: Boolean, promptVersion: String?, passage: AiQuestionPassage?
        ) = AiMessage(messages.size + 1L, conversationId, role, content, crisis, promptVersion, "t", passage).also { messages += it }

        override suspend fun conversations() = conversations.toList()
        override suspend fun messages(conversationId: Long) = messages.filter { it.conversationId == conversationId }
        override suspend fun deleteConversation(conversationId: Long) = Unit
        override suspend fun setFailure(conversationId: Long, failure: AiAskResult.Failure?) = Unit
        override suspend fun failure(conversationId: Long): AiAskResult.Failure? = null
    }

    private class FakeSettings : AskSettings {
        override var noticeAccepted = true
        override var limit: AiAskResult.Failure? = null
        override var remainingToday: RemainingToday? = null
        override var dailyLimit = 15
    }

    private val store = FakeStore()
    private val viewModel = AskViewModel(AiHelperRepository(store, AiHelperApi()), FakeSettings())

    /** The chat as the Ask tab shows it; [landscape] gives it a phone's landscape height. */
    private fun showChat(landscape: Boolean = false) {
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                if (landscape) {
                    screenWidthDp = 780
                    screenHeightDp = 360
                    orientation = Configuration.ORIENTATION_LANDSCAPE
                }
            }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                BibleAppTheme {
                    val state by viewModel.state.collectAsState()
                    val draft by viewModel.draft.collectAsState()
                    AskChat(
                        state = state,
                        draft = draft,
                        online = true,
                        modifier = Modifier,
                        onDraftChange = viewModel::onDraftChange,
                        onSend = {},
                        onStarter = { _, _ -> },
                        onRetry = {},
                        onSignInClick = {},
                        onRemovePassage = viewModel::removePassage,
                        answer = { _, _ -> }
                    )
                }
            }
        }
    }

    private fun tapsTheXOffANewQuestion(landscape: Boolean) {
        val question = context.getString(R.string.ai_passage_default_question)
        compose.runOnUiThread { viewModel.startWithPassage(passage, question) }
        showChat(landscape)
        compose.onNodeWithText(passage.label).assertExists()

        compose.onNodeWithContentDescription(removeLabel).performClick()

        compose.onNodeWithText(passage.label).assertDoesNotExist()
        compose.onNodeWithText(question).assertDoesNotExist()
        assertNull(viewModel.state.value.passage)
        assertEquals("", viewModel.draft.value)
    }

    @Test
    fun tappingTheXRemovesThePassageInPortrait() = tapsTheXOffANewQuestion(landscape = false)

    @Test
    fun tappingTheXRemovesThePassageInLandscape() = tapsTheXOffANewQuestion(landscape = true)

    @Test
    fun aPassageRemovedInAReopenedConversationStaysRemoved() {
        // A conversation already asked about the passage: reopening it puts the passage back on (#281).
        store.conversations += AiConversation(1L, "John 13:35", "t", "t")
        store.messages += AiMessage(1L, 1L, AiRole.USER, "What does this passage mean?", createdAt = "t", passage = passage)
        store.messages += AiMessage(2L, 1L, AiRole.ASSISTANT, "Love marks the disciples.", createdAt = "t")
        showChat()
        compose.runOnUiThread { viewModel.openConversation(1L) }
        compose.waitUntil { viewModel.state.value.conversationId == 1L }
        compose.onNodeWithContentDescription(removeLabel).assertExists()

        compose.onNodeWithContentDescription(removeLabel).performClick()
        compose.onNodeWithContentDescription(removeLabel).assertDoesNotExist()
        compose.runOnUiThread {
            viewModel.newConversation()
            viewModel.openConversation(1L)
        }
        compose.waitUntil { viewModel.state.value.conversationId == 1L }

        compose.onNodeWithContentDescription(removeLabel).assertDoesNotExist()
        assertNull(viewModel.state.value.passage)
    }
}
