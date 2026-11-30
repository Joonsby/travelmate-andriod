package com.joonsby.travelmate.feature.trips.chat

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException

/**
 * 캐시 폴더(cache/attachments)의 파일을 다른 앱에 잠깐 건네는 통로.
 * 카메라가 찍은 사진을 여기에 쓰고, 공유·파일 열기·사진 복사도 이 주소로 넘긴다.
 * 매니페스트 등록 필요: authorities = "${applicationId}.attachments", exported=false, grantUriPermissions=true
 */
class AttachmentFileProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun fileFor(uri: Uri): File? {
        val context = context ?: return null
        val root = root(context).canonicalFile
        val relative = uri.path?.trimStart('/')?.takeIf { it.isNotEmpty() } ?: return null
        val file = File(root, relative).canonicalFile
        return file.takeIf { it.path.startsWith(root.path + File.separator) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = fileFor(uri) ?: throw FileNotFoundException(uri.toString())
        if (mode.contains('w')) file.parentFile?.mkdirs()
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val file = fileFor(uri) ?: return null
        val columns = (projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            .filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }
            .toTypedArray()
        return MatrixCursor(columns, 1).apply {
            addRow(columns.map<String, Any> { if (it == OpenableColumns.DISPLAY_NAME) file.name else file.length() }.toTypedArray())
        }
    }

    override fun getType(uri: Uri): String? = fileFor(uri)?.let { mimeType(it.name) }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        fun authority(context: Context) = "${context.packageName}.attachments"

        fun root(context: Context): File = File(context.cacheDir, "attachments").apply { mkdirs() }

        /** 새 빈 파일 자리. folder 를 주면 그 아래(원래 파일 이름을 지키려고 겹치지 않는 폴더를 쓴다) */
        fun newFile(context: Context, name: String, folder: String? = null): File {
            val dir = folder?.let { File(root(context), it).apply { mkdirs() } } ?: root(context)
            val safe = name.replace('/', '_').replace('\\', '_').ifBlank { "file" }
            return File(dir, safe)
        }

        fun uriFor(context: Context, file: File): Uri {
            val root = root(context).canonicalFile
            val relative = file.canonicalFile.path.removePrefix(root.path).trimStart(File.separatorChar)
            val builder = Uri.Builder().scheme("content").authority(authority(context))
            relative.split(File.separatorChar).filter { it.isNotEmpty() }.forEach { builder.appendPath(it) }
            return builder.build()
        }

        fun mimeType(name: String): String? =
            name.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() }
                ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
    }
}
