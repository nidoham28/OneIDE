package com.nidoham.oneide.fetures.project

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Locale

data class PackageItem(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val children: List<PackageItem> = emptyList(),
)

class PackageManagement(storagePath: String) {
    private val root = File(storagePath).canonicalFile

    val rootPath: String
        get() = root.path

    fun getStructure(): PackageItem {
        requireRootDirectory()
        return buildItem(root)
    }

    fun createFile(relativePath: String, content: String = ""): String {
        requireRootDirectory()
        val target = resolve(relativePath)
        val parent = target.parentFile
        if (parent == null || !parent.isDirectory) {
            throw IOException("The parent directory does not exist.")
        }
        if (!target.createNewFile()) {
            throw IOException("The file already exists or could not be created.")
        }
        var writeCompleted = false
        try {
            if (content.isNotEmpty()) target.writeText(content)
            writeCompleted = true
        } finally {
            if (!writeCompleted) target.delete()
        }
        return relativePath(target)
    }

    fun createDirectory(relativePath: String): String {
        requireRootDirectory()
        val target = resolve(relativePath)
        val parent = target.parentFile
        if (parent == null || !parent.isDirectory) {
            throw IOException("The parent directory does not exist.")
        }
        if (!target.mkdir()) {
            throw IOException("The directory already exists or could not be created.")
        }
        return relativePath(target)
    }

    fun readFile(relativePath: String): String {
        requireRootDirectory()
        val file = resolve(relativePath)
        if (!file.isFile) throw IOException("The requested path is not a file.")
        return file.readText()
    }

    fun updateFile(relativePath: String, content: String) {
        requireRootDirectory()
        val file = resolve(relativePath)
        if (!file.isFile) throw IOException("The requested path is not a file.")
        file.writeText(content)
    }

    fun rename(relativePath: String, newName: String): String {
        requireRootDirectory()
        val selected = resolve(relativePath)
        if (selected == root || !exists(selected)) {
            throw IOException("The project item does not exist or cannot be renamed.")
        }
        validateName(newName)
        val parent = selected.parentFile
            ?: throw IOException("The project item does not have a parent directory.")
        val target = File(parent, newName).absoluteFile.toPath().normalize().toFile()
        ensureInsideRoot(target)
        if (target == selected) return relativePath(selected)
        if (exists(target)) throw IOException("An item with that name already exists.")
        if (!selected.renameTo(target)) throw IOException("Could not rename the project item.")
        return relativePath(target)
    }

    fun remove(relativePath: String) {
        requireRootDirectory()
        val target = resolve(relativePath)
        if (target == root || !exists(target)) {
            throw IOException("The project item does not exist or cannot be removed.")
        }
        deleteWithoutFollowingLinks(target)
    }

    private fun buildItem(file: File): PackageItem {
        val children = if (file.isDirectory && !Files.isSymbolicLink(file.toPath())) {
            val entries = file.listFiles()
                ?: throw IOException("Could not read directory: ${file.path}")
            entries.map { child ->
                ensureInsideRoot(child)
                buildItem(child)
            }.sortedWith(
                compareBy<PackageItem> { !it.isDirectory }
                    .thenBy { it.name.lowercase(Locale.ROOT) },
            )
        } else {
            emptyList()
        }
        return PackageItem(
            name = file.name,
            relativePath = if (file == root) "" else relativePath(file),
            isDirectory = file.isDirectory,
            children = children,
        )
    }

    private fun resolve(relativePath: String): File {
        if (relativePath.isBlank()) throw IOException("A project-relative path is required.")
        val target = File(root, relativePath).absoluteFile.toPath().normalize().toFile()
        ensureInsideRoot(target)
        return target
    }

    private fun relativePath(file: File): String =
        file.relativeTo(root).path.replace(File.separatorChar, '/')

    private fun requireRootDirectory() {
        if (!root.isDirectory) throw IOException("The project root is not a directory: ${root.path}")
    }

    private fun ensureInsideRoot(file: File) {
        if (!file.canonicalFile.toPath().startsWith(root.toPath())) {
            throw IOException("The requested path is outside the project root.")
        }
    }

    private fun exists(file: File): Boolean =
        file.exists() || Files.isSymbolicLink(file.toPath())

    private fun validateName(name: String) {
        if (
            name.isBlank() ||
            name == "." ||
            name == ".." ||
            '/' in name ||
            '\\' in name
        ) {
            throw IOException("A valid single-item name is required.")
        }
    }

    private fun deleteWithoutFollowingLinks(file: File) {
        if (Files.isSymbolicLink(file.toPath())) {
            if (!file.delete()) throw IOException("Could not remove the project item.")
            return
        }
        if (file.isDirectory) {
            val children = file.listFiles()
                ?: throw IOException("Could not read directory: ${file.path}")
            children.forEach(::deleteWithoutFollowingLinks)
        }
        if (!file.delete()) throw IOException("Could not remove the project item.")
    }
}
