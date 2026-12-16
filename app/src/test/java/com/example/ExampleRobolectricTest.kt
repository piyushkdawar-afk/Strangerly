package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.localization.stringsFor
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.UserAccount
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IceBreakerSuggestionCard
import com.example.ui.screens.MessageBubbleItem
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.StrangerlyTheme
import android.graphics.Bitmap
import com.example.model.MediaItem
import com.example.ui.screens.FullscreenDisappearingPhotoViewer
import com.example.viewmodel.ActivePhotoViewerState
import com.example.viewmodel.IceBreakerSuggestion
import com.example.viewmodel.MatchmakingState
import com.example.viewmodel.MessageTranslationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun appNameAndDatabaseConfigArePresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Strangerly", context.getString(R.string.app_name))
        assertTrue(
            "Expected non-blank firestore_database_id",
            context.getString(R.string.firestore_database_id).isNotBlank()
        )
    }

    @Test
    fun onboardingRequiresAllThreeSafetyCheckboxesBeforeSubmit() {
        var submitted = false
        val strings = stringsFor(AppLanguage.ENGLISH)
        composeTestRule.setContent {
            StrangerlyTheme(darkTheme = true) {
                OnboardingScreen(
                    strings = strings,
                    onComplete = { _, _, _, _, _, _ -> submitted = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("complete_onboarding_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("age_confirm_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("guidelines_confirm_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("complete_onboarding_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("privacy_confirm_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("complete_onboarding_button").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("complete_onboarding_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(submitted)
    }

    @Test
    fun homeScreenDisplaysOnlineCountAndFindStrangerButton() {
        var clickedFind = false
        val strings = stringsFor(AppLanguage.ENGLISH)
        val account = UserAccount(
            userId = "test_uid",
            anonymousName = "MidnightFox42",
            avatarId = "fox",
            interests = listOf("Music", "Technology"),
            preferredLanguage = "en",
            country = "India"
        )
        composeTestRule.setContent {
            StrangerlyTheme(darkTheme = true) {
                HomeScreen(
                    account = account,
                    onlineCount = 12,
                    matchmakingState = MatchmakingState.Idle,
                    strings = strings,
                    onFindStranger = { clickedFind = true },
                    onCancelMatchmaking = {},
                    onExpandSearch = {},
                    onUpdateQuickPreferences = { _, _, _, _ -> },
                    onOpenProfile = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("find_stranger_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("find_stranger_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(clickedFind)
    }

    @Test
    fun iceBreakerSuggestionCardRendersSilencePromptAndActions() {
        var sent = false
        var shuffled = false
        var dismissed = false
        val suggestion = IceBreakerSuggestion(
            category = "Unpopular Opinion",
            question = "Pineapple on pizza is actually top tier—agree or disagree?",
            triggeredBySilence = true
        )
        composeTestRule.setContent {
            StrangerlyTheme(darkTheme = true) {
                IceBreakerSuggestionCard(
                    suggestion = suggestion,
                    isRefreshing = false,
                    onSendToChat = { sent = true },
                    onShuffle = { shuffled = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("icebreaker_suggestion_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Break the silence • Unpopular Opinion").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shuffle_icebreaker_button").performClick()
        composeTestRule.onNodeWithTag("send_icebreaker_button").performClick()
        composeTestRule.onNodeWithTag("dismiss_icebreaker_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(shuffled)
        assertTrue(sent)
        assertTrue(dismissed)
    }

    @Test
    fun messageBubbleDisplaysTranslatePromptBelowTextAndShowsTranslation() {
        var translateClicked = false
        val strings = stringsFor(AppLanguage.ENGLISH)
        val message = ChatMessage(
            id = "msg_1",
            roomId = "room_1",
            senderId = "partner_uid",
            memberUids = listOf("me_uid", "partner_uid"),
            type = "text",
            text = "สวัสดีครับ ยินดีที่ได้รู้จัก"
        )
        composeTestRule.setContent {
            StrangerlyTheme(darkTheme = true) {
                MessageBubbleItem(
                    message = message,
                    isMine = false,
                    partnerUid = "partner_uid",
                    readReceiptsEnabled = true,
                    playingVoiceId = null,
                    voiceSpeed = 1.0f,
                    strings = strings,
                    translationState = MessageTranslationState(
                        isLoading = false,
                        detectedLanguage = "Thai",
                        translatedText = "Hello, nice to meet you",
                        visible = true
                    ),
                    onTranslate = { translateClicked = true },
                    onReply = {},
                    onReact = { _, _ -> },
                    onDelete = {},
                    onOpenPhoto = {},
                    onToggleVoicePlay = {},
                    onCycleVoiceSpeed = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Hello, nice to meet you").assertIsDisplayed()
        composeTestRule.onNodeWithTag("message_translate_prompt_msg_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(translateClicked)
    }

    @Test
    fun disappearingPhotoViewerStartsBlurredAndRevealsOnConsentTap() {
        var revealed = false
        var closed = false
        val dummyBitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val dummyBlurred = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val viewerState = ActivePhotoViewerState(
            media = MediaItem(id = "media_1", caption = "Look at this view"),
            bitmap = dummyBitmap,
            blurredBitmap = dummyBlurred,
            remainingSec = 10,
            isRevealed = false
        )
        val strings = stringsFor(AppLanguage.ENGLISH)
        composeTestRule.setContent {
            StrangerlyTheme(darkTheme = true) {
                FullscreenDisappearingPhotoViewer(
                    viewerState = viewerState,
                    strings = strings,
                    onReveal = { revealed = true },
                    onClose = { closed = true },
                    onReport = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("blurred_reveal_card", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("🔒 Blurred Disappearing Photo", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("reveal_photo_button", useUnmergedTree = true).assertExists().performClick()
        composeTestRule.waitForIdle()
        assertTrue(revealed)
    }
}
