package com.nidoham.oneide.fetures.console.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsoleScreenTest {
    @Test
    fun buildsJavaCompileAndRunCommand() {
        assertEquals(
            "cd -- '/workspace/my project' && javac -d . 'src/Main.java' && java 'Main'",
            buildProjectCommand("/workspace/my project", "Java", "src/Main.java"),
        )
    }
}
