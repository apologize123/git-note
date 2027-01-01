package com.git.note.data

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NoteImageStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `imported image is written atomically and leaves no temp file`() {
        val media = File(folder.root, "media").apply { mkdirs() }
        val bytes = byteArrayOf(1, 2, 3, 4)

        val file = writeImportedImage(media, "png", ByteArrayInputStream(bytes))

        assertTrue(file.isFile)
        assertTrue(file.name.startsWith("img_"))
        assertTrue(file.name.endsWith(".png"))
        assertArrayEquals(bytes, file.readBytes())
        assertTrue(media.listFiles().orEmpty().none { it.name.startsWith(".mynote-tmp-") })
    }

    @Test
    fun `empty image stream fails without leaving any file`() {
        val media = File(folder.root, "empty-media").apply { mkdirs() }

        val result = runCatching {
            writeImportedImage(media, "jpg", ByteArrayInputStream(ByteArray(0)))
        }

        assertTrue(result.isFailure)
        assertTrue(media.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `failing image stream cleans its temporary file`() {
        val media = File(folder.root, "broken-media").apply { mkdirs() }
        val failing = object : InputStream() {
            private var reads = 0
            override fun read(): Int {
                if (reads++ == 0) return 1
                throw IOException("boom")
            }
        }

        val result = runCatching { writeImportedImage(media, "jpg", failing) }

        assertTrue(result.isFailure)
        assertTrue(media.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `repeated imports produce distinct files without overwriting`() {
        val media = File(folder.root, "unique-media").apply { mkdirs() }

        val first = writeImportedImage(media, "jpg", ByteArrayInputStream(byteArrayOf(1)))
        val second = writeImportedImage(media, "jpg", ByteArrayInputStream(byteArrayOf(2)))

        assertNotEquals(first.name, second.name)
        assertEquals(2, media.listFiles().orEmpty().count { it.isFile })
        assertArrayEquals(byteArrayOf(1), first.readBytes())
        assertArrayEquals(byteArrayOf(2), second.readBytes())
        assertTrue(media.listFiles().orEmpty().none { it.name.startsWith(".mynote-tmp-") })
    }
}
