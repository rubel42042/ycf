package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BadgeStyle
import com.example.data.local.LaunchMode
import com.example.data.repository.BatchCloneRequest
import com.example.data.repository.CloneRepository
import com.example.data.system.CloneSandboxManager
import com.example.data.system.InstalledApp
import com.example.data.system.InstalledAppsProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
        assertEquals("MultiClone", appName)
    }

    @Test
    fun `batch clone supports 100 clones per app and enforces cap`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CloneRepository(
            cloneDao = db.cloneDao(),
            appsProvider = InstalledAppsProvider(context),
            sandboxManager = CloneSandboxManager(context)
        )
        val targetApp = InstalledApp(
            packageName = "com.demo.sampleapp",
            appName = "SampleApp",
            versionName = "2.0",
            versionCode = 2L,
            isSystemApp = false,
            apkSizeBytes = 1024L,
            canLaunchNatively = true,
            suggestedWebUrl = null
        )

        val result100 = repo.batchCreateClones(
            request = BatchCloneRequest(
                app = targetApp,
                count = 100,
                labelTemplate = "{App} #{N}",
                badgeColorArgb = CloneRepository.AUTO_ROTATE_COLOR,
                badgeStyle = BadgeStyle.PILL,
                randomizeIdentity = true,
                isolateStorage = true,
                launchMode = LaunchMode.NATIVE,
                webSandboxUrl = ""
            ),
            onProgress = { _, _ -> }
        )
        assertEquals(100, result100.createdCount)
        assertEquals(100, result100.totalForApp)

        val overflowResult = repo.batchCreateClones(
            request = BatchCloneRequest(
                app = targetApp,
                count = 5,
                labelTemplate = "{App} #{N}",
                badgeColorArgb = CloneRepository.AUTO_ROTATE_COLOR,
                badgeStyle = BadgeStyle.PILL,
                randomizeIdentity = true,
                isolateStorage = true,
                launchMode = LaunchMode.NATIVE,
                webSandboxUrl = ""
            ),
            onProgress = { _, _ -> }
        )
        assertEquals(0, overflowResult.createdCount)
        assertTrue(overflowResult.cappedByLimit)
        db.close()
    }
}
