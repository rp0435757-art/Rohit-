package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipFile

data class ImportedLocalSeries(
    val series: SeriesEntity,
    val chapter: ChapterEntity
)

class LocalComicImporter(private val context: Context) {

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    private fun cbzRoot(): File = File(context.filesDir, "local_cbz").apply { mkdirs() }
    private fun chaptersRoot(): File = File(context.filesDir, "local_chapters").apply { mkdirs() }
    private fun coversRoot(): File = File(context.filesDir, "local_covers").apply { mkdirs() }
    private fun readerCacheRoot(): File = File(context.cacheDir, "cbz_pages").apply { mkdirs() }

    suspend fun importCbz(
        uri: Uri,
        customTitle: String? = null,
        originTag: String = "LOCAL"
    ): Result<ImportedLocalSeries> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryDisplayName(uri) ?: "Comic_${System.currentTimeMillis()}.cbz"
            val baseTitle = customTitle?.takeIf { it.isNotBlank() }
                ?: fileName.substringBeforeLast(".").replace('_', ' ').replace('-', ' ').trim()
                    .ifBlank { "Imported Comic" }

            val seriesId = "local_cbz_${UUID.randomUUID()}"
            val chapterId = "${seriesId}_ch1"
            val destCbz = File(cbzRoot(), "$seriesId.cbz")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destCbz).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected file")

            val pageEntries = listCbzImageEntries(destCbz)
            if (pageEntries.isEmpty()) {
                destCbz.delete()
                error("Archive contains no supported images (JPG, PNG, WebP)")
            }

            // Extract first image as cover thumbnail
            val coverFile = File(coversRoot(), "$seriesId.cover")
            ZipFile(destCbz).use { zip ->
                val firstEntry = zip.getEntry(pageEntries.first())
                if (firstEntry != null) {
                    zip.getInputStream(firstEntry).use { input ->
                        FileOutputStream(coverFile).use { output -> input.copyTo(output) }
                    }
                }
            }

            val now = System.currentTimeMillis()
            val series = SeriesEntity(
                id = seriesId,
                title = baseTitle,
                description = "Imported local CBZ archive ($fileName) with ${pageEntries.size} pages. Stored privately on this device for offline reading.",
                author = "Local Import",
                artist = "",
                coverSource = if (coverFile.exists()) coverFile.absolutePath else null,
                originType = originTag,
                status = "Local",
                year = null,
                tagsCsv = "CBZ,Offline",
                isLocal = true,
                inLibrary = true,
                totalChapters = 1,
                readChapters = 0,
                addedAt = now
            )

            val chapter = ChapterEntity(
                id = chapterId,
                seriesId = seriesId,
                title = baseTitle,
                chapterNumber = "1",
                volume = null,
                scanlator = "Local CBZ",
                pageCount = pageEntries.size,
                publishedAt = null,
                isLocal = true,
                localPath = destCbz.absolutePath,
                sortOrder = 1f
            )

            ImportedLocalSeries(series, chapter)
        }
    }

    suspend fun importImagesAsChapter(
        uris: List<Uri>,
        title: String,
        originTag: String = "LOCAL"
    ): Result<ImportedLocalSeries> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.isNotEmpty()) { "Select at least one image" }
            val cleanTitle = title.trim().ifBlank { "Imported Chapter" }
            val seriesId = "local_img_${UUID.randomUUID()}"
            val chapterId = "${seriesId}_ch1"
            val chapterDir = File(chaptersRoot(), chapterId).apply { mkdirs() }

            val copiedPaths = mutableListOf<String>()
            uris.forEachIndexed { index, uri ->
                val ext = context.contentResolver.getType(uri)?.substringAfterLast("/")
                    ?.takeIf { it in imageExtensions } ?: "jpg"
                val destFile = File(chapterDir, "page_${index.toString().padStart(4, '0')}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    copiedPaths.add(destFile.absolutePath)
                }
            }

            if (copiedPaths.isEmpty()) {
                chapterDir.deleteRecursively()
                error("Could not copy the selected images")
            }

            val coverFile = File(coversRoot(), "$seriesId.cover")
            File(copiedPaths.first()).copyTo(coverFile, overwrite = true)

            val now = System.currentTimeMillis()
            val series = SeriesEntity(
                id = seriesId,
                title = cleanTitle,
                description = "Imported local image chapter with ${copiedPaths.size} pages. Stored privately on this device for offline reading.",
                author = "Local Import",
                artist = "",
                coverSource = coverFile.absolutePath,
                originType = originTag,
                status = "Local",
                year = null,
                tagsCsv = "Images,Offline",
                isLocal = true,
                inLibrary = true,
                totalChapters = 1,
                readChapters = 0,
                addedAt = now
            )

            val chapter = ChapterEntity(
                id = chapterId,
                seriesId = seriesId,
                title = cleanTitle,
                chapterNumber = "1",
                volume = null,
                scanlator = "Photo Picker",
                pageCount = copiedPaths.size,
                publishedAt = null,
                isLocal = true,
                localPath = chapterDir.absolutePath,
                sortOrder = 1f
            )

            ImportedLocalSeries(series, chapter)
        }
    }

    suspend fun appendImagesChapterToSeries(
        seriesId: String,
        uris: List<Uri>,
        chapterNumber: String,
        chapterTitle: String
    ): Result<ChapterEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.isNotEmpty()) { "Select at least one image" }
            val chapterId = "${seriesId}_ch_${UUID.randomUUID().toString().take(8)}"
            val chapterDir = File(chaptersRoot(), chapterId).apply { mkdirs() }
            var count = 0
            uris.forEachIndexed { index, uri ->
                val ext = context.contentResolver.getType(uri)?.substringAfterLast("/")
                    ?.takeIf { it in imageExtensions } ?: "jpg"
                val destFile = File(chapterDir, "page_${index.toString().padStart(4, '0')}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                if (destFile.exists() && destFile.length() > 0L) count++
            }
            if (count == 0) {
                chapterDir.deleteRecursively()
                error("No readable images imported")
            }
            val sortVal = chapterNumber.toFloatOrNull() ?: 1f
            ChapterEntity(
                id = chapterId,
                seriesId = seriesId,
                title = chapterTitle.ifBlank { "Chapter $chapterNumber" },
                chapterNumber = chapterNumber.ifBlank { "1" },
                volume = null,
                scanlator = "Local Images",
                pageCount = count,
                publishedAt = null,
                isLocal = true,
                localPath = chapterDir.absolutePath,
                sortOrder = sortVal
            )
        }
    }

    suspend fun loadLocalChapterPages(chapter: ChapterEntity): Result<List<File>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val path = chapter.localPath ?: error("Local file missing")
                val target = File(path)
                if (!target.exists()) error("Local file is no longer available on device")

                if (target.isDirectory) {
                    target.listFiles()
                        ?.filter { it.isFile && it.extension.lowercase() in imageExtensions }
                        ?.sortedWith(naturalFileComparator())
                        .orEmpty()
                        .also { if (it.isEmpty()) error("No image pages found") }
                } else {
                    val outDir = File(readerCacheRoot(), chapter.id)
                    val entries = listCbzImageEntries(target)
                    if (entries.isEmpty()) error("CBZ archive has no images")

                    val existing = outDir.listFiles()?.filter { it.isFile }?.sortedWith(naturalFileComparator()).orEmpty()
                    if (existing.size == entries.size) return@runCatching existing

                    outDir.deleteRecursively()
                    outDir.mkdirs()

                    val extracted = mutableListOf<File>()
                    ZipFile(target).use { zip ->
                        entries.forEachIndexed { index, name ->
                            val entry = zip.getEntry(name) ?: return@forEachIndexed
                            val ext = name.substringAfterLast('.', "jpg").lowercase()
                            val outFile = File(outDir, "p_${index.toString().padStart(4, '0')}.$ext")
                            zip.getInputStream(entry).use { input ->
                                FileOutputStream(outFile).use { output -> input.copyTo(output) }
                            }
                            extracted.add(outFile)
                        }
                    }
                    extracted
                }
            }
        }

    fun deleteLocalFilesForSeries(series: SeriesEntity, chapters: List<ChapterEntity>) {
        if (!series.isLocal) return
        series.coverSource?.let { File(it).delete() }
        chapters.forEach { ch ->
            ch.localPath?.let { path ->
                val f = File(path)
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            }
            File(readerCacheRoot(), ch.id).deleteRecursively()
        }
    }

    fun clearPageCache() {
        readerCacheRoot().deleteRecursively()
    }

    fun computeLocalStorageBytes(): Long {
        return folderSize(cbzRoot()) + folderSize(chaptersRoot()) +
            folderSize(coversRoot()) + folderSize(readerCacheRoot())
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun listCbzImageEntries(cbzFile: File): List<String> {
        return ZipFile(cbzFile).use { zip ->
            zip.entries().asSequence()
                .filter { !it.isDirectory }
                .map { it.name }
                .filter { name ->
                    !name.contains("__MACOSX") &&
                        name.substringAfterLast('/').startsWith(".").not() &&
                        name.substringAfterLast('.', "").lowercase() in imageExtensions
                }
                .sortedWith(naturalStringComparator())
                .toList()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun naturalFileComparator(): Comparator<File> =
        compareBy(naturalStringComparator()) { it.name }

    private fun naturalStringComparator(): Comparator<String> {
        val tokenRegex = Regex("(\\d+|\\D+)")
        return Comparator { a, b ->
            val ta = tokenRegex.findAll(a.lowercase()).map { it.value }.toList()
            val tb = tokenRegex.findAll(b.lowercase()).map { it.value }.toList()
            val len = minOf(ta.size, tb.size)
            for (i in 0 until len) {
                val pa = ta[i]
                val pb = tb[i]
                val na = pa.toLongOrNull()
                val nb = pb.toLongOrNull()
                val cmp = if (na != null && nb != null) {
                    na.compareTo(nb)
                } else {
                    pa.compareTo(pb)
                }
                if (cmp != 0) return@Comparator cmp
            }
            ta.size.compareTo(tb.size)
        }
    }
}
