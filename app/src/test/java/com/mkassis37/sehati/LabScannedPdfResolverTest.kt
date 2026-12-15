package com.mkassis37.sehati

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabScannedPdfResolverTest {

    @Test
    fun acceptsExistingScannerPdfInsidePrivateDirectory() {
        val directory = Files.createTempDirectory("sehati-scanner-test").toFile()
        try {
            val pdf = File.createTempFile("sehati-scan-test-", ".pdf", directory)
            pdf.writeBytes("%PDF-test".toByteArray())

            assertEquals(pdf.canonicalFile, resolveScannedLabPdf(directory, pdf.name))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongPrefixTraversalAndMissingFiles() {
        val directory = Files.createTempDirectory("sehati-scanner-test").toFile()
        try {
            val other = File(directory, "medical-report.pdf").apply { writeText("%PDF-test") }

            assertNull(resolveScannedLabPdf(directory, other.name))
            assertNull(resolveScannedLabPdf(directory, "sehati-scan-../../outside.pdf"))
            assertNull(resolveScannedLabPdf(directory, "sehati-scan-missing.pdf"))
            assertNull(resolveScannedLabPdf(directory, null))
            assertTrue(other.delete())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsOversizedScannerPdf() {
        val directory = Files.createTempDirectory("sehati-scanner-test").toFile()
        try {
            val pdf = File.createTempFile("sehati-scan-large-", ".pdf", directory)
            RandomAccessFile(pdf, "rw").use { it.setLength(25L * 1024L * 1024L + 1L) }

            assertNull(resolveScannedLabPdf(directory, pdf.name))
        } finally {
            directory.deleteRecursively()
        }
    }
}
