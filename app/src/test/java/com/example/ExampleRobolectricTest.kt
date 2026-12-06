package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.OrientationOption
import com.example.data.model.PageSizeOption
import com.example.engine.FileExportHelper
import com.example.engine.PdfEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches PinkScan`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PinkScan", context.getString(R.string.app_name))
    }

    @Test
    fun `parsePageRange handles ranges singletons and bounds`() {
        assertEquals(listOf(0, 1, 2, 4), PdfEngine.parsePageRange("1-3, 5", totalPages = 6))
        assertEquals(listOf(0, 1, 2), PdfEngine.parsePageRange("", totalPages = 3))
        assertEquals(listOf(2, 1, 0), PdfEngine.parsePageRange("3-1", totalPages = 4))
    }

    @Test
    fun `resolvePageDimensions respects orientation and A4 standard`() {
        assertEquals(595 to 842, PdfEngine.resolvePageDimensions(PageSizeOption.A4, OrientationOption.PORTRAIT, 1200, 800))
        assertEquals(842 to 595, PdfEngine.resolvePageDimensions(PageSizeOption.A4, OrientationOption.LANDSCAPE, 800, 1200))
        assertEquals(842 to 595, PdfEngine.resolvePageDimensions(PageSizeOption.A4, OrientationOption.AUTO, 1600, 900))
    }

    @Test
    fun `formatFileSize formats bytes KB and MB cleanly`() {
        assertEquals("512 B", FileExportHelper.formatFileSize(512))
        assertEquals("2.0 KB", FileExportHelper.formatFileSize(2048))
        assertEquals("1.50 MB", FileExportHelper.formatFileSize(1_572_864))
    }
}
