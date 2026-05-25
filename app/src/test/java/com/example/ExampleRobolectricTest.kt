package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.viewmodel.MusicPlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Navidrome Player", appName)
  }

  @Test
  fun testViewModelInitialization() {
    val application = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = MusicPlayerViewModel(application)
    assertNotNull(viewModel)
  }

  @Test
  fun testConnectDemoAndPlayback() {
    val application = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = MusicPlayerViewModel(application)
    
    // Connect demo server
    viewModel.connectDemo()
    
    // After connection, check if we can play a mock song
    val mockSong = com.example.data.database.CachedSong(
        id = "test_song_1",
        title = "Test Song",
        artist = "Test Artist",
        album = "Test Album",
        duration = 120,
        coverArtUrl = null,
        playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
        genre = "Test Genre",
        year = 2026,
        isLocalMock = true
    )
    
    viewModel.playSong(mockSong)
    assertEquals(mockSong.id, viewModel.currentSong.value?.id)
    
    // Toggle play-pause
    viewModel.togglePlayPause()
  }
}
