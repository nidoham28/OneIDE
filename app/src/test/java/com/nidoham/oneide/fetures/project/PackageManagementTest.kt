package com.nidoham.oneide.fetures.project

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PackageManagementTest {
    private lateinit var projectRoot: File
    private lateinit var packages: PackageManagement

    @Before
    fun setUp() {
        projectRoot = Files.createTempDirectory("package-management-test").toFile()
        packages = PackageManagement(projectRoot.path)
    }

    @After
    fun tearDown() {
        projectRoot.deleteRecursively()
    }

    @Test
    fun scansNestedFoldersAndFilesAndSupportsCrud() {
        packages.createDirectory("src")
        packages.createDirectory("src/main")
        packages.createFile("src/main/App.kt", "initial")

        val structure = packages.getStructure()
        assertEquals(projectRoot.name, structure.name)
        assertEquals("src/main/App.kt", structure.children.single()
            .children.single().children.single().relativePath)
        assertEquals("initial", packages.readFile("src/main/App.kt"))

        packages.updateFile("src/main/App.kt", "updated")
        assertEquals("updated", packages.readFile("src/main/App.kt"))

        assertEquals("src/main/Renamed.kt", packages.rename("src/main/App.kt", "Renamed.kt"))
        packages.remove("src")
        assertFalse(File(projectRoot, "src").exists())
    }

    @Test
    fun rejectsPathsOutsideProjectAndCannotRemoveProjectRoot() {
        val outside = Files.createTempFile("outside-project", ".txt").toFile()
        try {
            assertThrows(IOException::class.java) {
                packages.createFile("../${outside.name}")
            }
            assertThrows(IOException::class.java) {
                packages.remove("")
            }
            assertTrue(outside.exists())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun reportsInvalidProjectRoot() {
        val missingRoot = File(projectRoot, "missing")
        assertThrows(IOException::class.java) {
            PackageManagement(missingRoot.path).getStructure()
        }
    }
}
