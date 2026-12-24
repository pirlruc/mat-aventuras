package pt.mataventuras.app.ui.parent

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Only a device can make a PDF document. */
@RunWith(AndroidJUnit4::class)
class PdfPagesTest {
    @Test
    fun aLongListFillsTwoPages() {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "pages.pdf")
        file.outputStream().use { PdfPages.write(List(PdfPages.linesPerPage + 1) { "Linha $it" }, it) }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { assertEquals(2, it.pageCount) }
        }
        file.delete()
    }
}
