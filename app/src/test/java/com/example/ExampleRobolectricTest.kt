package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 31, 36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FMA", appName)
  }

  @Test
  fun `notification channel and monochrome icon work on supported APIs`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    NotificationHelper.ensureChannel(context)
    val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    assertNotNull(mgr.getNotificationChannel("fma_reminders"))
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_fma_notification))
  }
}
