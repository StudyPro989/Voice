package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `firebase app initializes from resources`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val result = com.example.firebase.ensureFirebaseInitialized(context)
    assertTrue(
      "Expected FirebaseApp init to succeed, got: ${result.exceptionOrNull()?.message}",
      result.isSuccess
    )
  }
}
