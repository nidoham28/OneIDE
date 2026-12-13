package com.nidoham.oneide.fetures.editor.screen

import android.os.Bundle
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.analysis.SimpleAnalyzeManager
import io.github.rosemoe.sora.lang.completion.CompletionHelper
import io.github.rosemoe.sora.lang.completion.CompletionItem
import io.github.rosemoe.sora.lang.completion.CompletionItemKind
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.completion.SimpleCompletionItem
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.ContentReference
import java.util.LinkedHashMap

internal class CodeEditorLanguage(language: String) : EmptyLanguage() {
    private val syntax = LanguageSyntax.forLanguage(language)
    private val analyzeManager = object : SimpleAnalyzeManager<Unit>() {
        override fun analyze(
            text: StringBuilder,
            delegate: SimpleAnalyzeManager<Unit>.Delegate<Unit>,
        ): Styles {
            val spans = MappedSpans.Builder()
            val state = LexerState()
            var lineNumber = 0
            var lineStart = 0

            for (index in 0..text.length) {
                if (index != text.length && text[index] != '\n') continue
                if (delegate.isCancelled) return Styles()
                highlightLine(
                    spans = spans,
                    lineNumber = lineNumber,
                    line = text.substring(lineStart, index),
                    syntax = syntax,
                    state = state,
                )
                lineNumber += 1
                lineStart = index + 1
            }

            spans.determine(lineNumber - 1)
            return Styles(spans.build())
        }
    }

    override fun getAnalyzeManager(): SimpleAnalyzeManager<Unit> = analyzeManager

    override fun requireAutoComplete(
        content: ContentReference,
        position: CharPosition,
        publisher: CompletionPublisher,
        extraArguments: Bundle,
    ) {
        val prefix = CompletionHelper.computePrefix(content, position) {
            it.isLetterOrDigit() || it == '_'
        }
        if (prefix.isEmpty()) return

        val suggestions = LinkedHashMap<String, CompletionItem>()
        syntax.suggestions.asSequence()
            .filter { it.text.startsWith(prefix) && it.text != prefix }
            .forEach { suggestion ->
                suggestions.putIfAbsent(
                    suggestion.text,
                    SimpleCompletionItem(
                        suggestion.text,
                        suggestion.description,
                        prefix.length,
                        suggestion.text,
                    ).kind(suggestion.kind),
                )
            }

        val identifierPattern = Regex("[A-Za-z_][A-Za-z0-9_]*")
        val lineLimit = minOf(content.getLineCount(), 500)
        for (line in 0 until lineLimit) {
            if (CompletionHelper.checkCancelled()) return
            identifierPattern.findAll(content.getLine(line))
                .map { it.value }
                .filter { it.startsWith(prefix) && it != prefix }
                .forEach { identifier ->
                    suggestions.putIfAbsent(
                        identifier,
                        SimpleCompletionItem(
                            identifier,
                            "Identifier",
                            prefix.length,
                            identifier,
                        ).kind(CompletionItemKind.Identifier),
                    )
                }
            if (suggestions.size >= 80) break
        }

        publisher.addItems(suggestions.values)
    }

    override fun destroy() {
        analyzeManager.destroy()
    }
}

private data class CompletionSuggestion(
    val text: String,
    val description: String,
    val kind: CompletionItemKind,
)

private data class LanguageSyntax(
    val keywords: Set<String>,
    val literals: Set<String>,
    val suggestions: List<CompletionSuggestion>,
    val hashComments: Boolean,
    val slashComments: Boolean,
    val blockComments: Boolean,
    val backtickStrings: Boolean,
) {
    companion object {
        fun forLanguage(language: String): LanguageSyntax {
            val normalizedLanguage = language.lowercase()
            val keywords = when (normalizedLanguage) {
                "python" -> setOf(
                    "and", "as", "assert", "async", "await", "break", "class", "continue",
                    "def", "del", "elif", "else", "except", "finally", "for", "from",
                    "global", "if", "import", "in", "is", "lambda", "nonlocal", "not",
                    "or", "pass", "raise", "return", "try", "while", "with", "yield",
                )
                "kotlin" -> setOf(
                    "as", "break", "class", "continue", "do", "else", "false", "for", "fun",
                    "if", "in", "interface", "is", "null", "object", "package", "return",
                    "super", "this", "throw", "true", "try", "typealias", "val", "var",
                    "when", "while",
                )
                "java" -> setOf(
                    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
                    "class", "const", "continue", "default", "do", "double", "else", "enum",
                    "extends", "final", "finally", "float", "for", "if", "implements",
                    "import", "instanceof", "int", "interface", "long", "native", "new",
                    "package", "private", "protected", "public", "return", "short", "static",
                    "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
                    "transient", "try", "void", "volatile", "while",
                )
                "javascript", "typescript" -> setOf(
                    "async", "await", "break", "case", "catch", "class", "const", "continue",
                    "debugger", "default", "delete", "do", "else", "export", "extends",
                    "false", "finally", "for", "from", "function", "if", "import", "in",
                    "instanceof", "let", "new", "null", "of", "return", "static", "super",
                    "switch", "this", "throw", "true", "try", "typeof", "var", "void",
                    "while", "yield",
                )
                else -> emptySet()
            }
            val builtIns = when (normalizedLanguage) {
                "python" -> listOf(
                    "print", "len", "range", "input", "int", "str", "float", "list", "dict",
                    "set", "tuple", "enumerate", "zip", "open", "sum", "min", "max", "abs",
                )
                "javascript", "typescript" -> listOf(
                    "console", "log", "Array", "Object", "String", "Number", "JSON", "Promise",
                    "Math", "parseInt", "setTimeout",
                )
                "kotlin", "java" -> listOf(
                    "println", "print", "String", "Int", "List", "Map", "Set", "Array",
                )
                else -> emptyList()
            }
            val keywordSuggestions = keywords.map {
                CompletionSuggestion(it, "Keyword", CompletionItemKind.Keyword)
            }
            val builtInSuggestions = builtIns.map {
                CompletionSuggestion(it, "Built-in", CompletionItemKind.Function)
            }

            return LanguageSyntax(
                keywords = keywords,
                literals = setOf("true", "false", "null", "none", "True", "False", "None"),
                suggestions = keywordSuggestions + builtInSuggestions,
                hashComments = normalizedLanguage == "python",
                slashComments = normalizedLanguage != "python",
                blockComments = normalizedLanguage != "python",
                backtickStrings = normalizedLanguage == "javascript" ||
                    normalizedLanguage == "typescript",
            )
        }
    }
}

private class LexerState(
    var blockComment: Boolean = false,
    var multilineStringDelimiter: String? = null,
)

private fun highlightLine(
    spans: MappedSpans.Builder,
    lineNumber: Int,
    line: String,
    syntax: LanguageSyntax,
    state: LexerState,
) {
    val normal = EditorColorScheme.TEXT_NORMAL
    spans.addIfNeeded(lineNumber, 0, normal.toLong())

    fun applyColor(start: Int, end: Int, color: Int) {
        if (end <= start) return
        spans.addIfNeeded(lineNumber, start, color.toLong())
        spans.addIfNeeded(lineNumber, end, normal.toLong())
    }

    var index = 0
    while (index < line.length) {
        val multilineDelimiter = state.multilineStringDelimiter
        if (multilineDelimiter != null) {
            val closingIndex = findUnescaped(line, multilineDelimiter, index)
            if (closingIndex < 0) {
                applyColor(index, line.length, EditorColorScheme.LITERAL)
                return
            }
            val end = closingIndex + multilineDelimiter.length
            applyColor(index, end, EditorColorScheme.LITERAL)
            state.multilineStringDelimiter = null
            index = end
            continue
        }

        if (state.blockComment) {
            val closingIndex = line.indexOf("*/", index)
            if (closingIndex < 0) {
                applyColor(index, line.length, EditorColorScheme.COMMENT)
                return
            }
            val end = closingIndex + 2
            applyColor(index, end, EditorColorScheme.COMMENT)
            state.blockComment = false
            index = end
            continue
        }

        if (syntax.hashComments && line[index] == '#') {
            applyColor(index, line.length, EditorColorScheme.COMMENT)
            return
        }
        if (syntax.slashComments && line.startsWith("//", index)) {
            applyColor(index, line.length, EditorColorScheme.COMMENT)
            return
        }
        if (syntax.blockComments && line.startsWith("/*", index)) {
            state.blockComment = true
            continue
        }

        val tripleQuote = if (syntax.hashComments) {
            when {
                line.startsWith("\"\"\"", index) -> "\"\"\""
                line.startsWith("'''", index) -> "'''"
                else -> null
            }
        } else {
            null
        }
        if (tripleQuote != null) {
            val closingIndex = findUnescaped(line, tripleQuote, index + tripleQuote.length)
            if (closingIndex < 0) {
                state.multilineStringDelimiter = tripleQuote
                applyColor(index, line.length, EditorColorScheme.LITERAL)
                return
            }
            val end = closingIndex + tripleQuote.length
            applyColor(index, end, EditorColorScheme.LITERAL)
            index = end
            continue
        }

        val current = line[index]
        if (current == '\'' || current == '"' || (current == '`' && syntax.backtickStrings)) {
            val end = findUnescaped(line, current.toString(), index + 1)
                .let { if (it < 0) line.length else it + 1 }
            applyColor(index, end, EditorColorScheme.LITERAL)
            index = end
            continue
        }

        if (current.isDigit()) {
            var end = index + 1
            while (end < line.length && (line[end].isLetterOrDigit() || line[end] == '.' || line[end] == '_')) {
                end += 1
            }
            applyColor(index, end, EditorColorScheme.LITERAL)
            index = end
            continue
        }

        if (current.isLetter() || current == '_' || (current == '$' && syntax.backtickStrings)) {
            var end = index + 1
            while (
                end < line.length &&
                (line[end].isLetterOrDigit() || line[end] == '_' || line[end] == '$')
            ) {
                end += 1
            }
            val token = line.substring(index, end)
            val color = when {
                token in syntax.keywords -> EditorColorScheme.KEYWORD
                token in syntax.literals -> EditorColorScheme.LITERAL
                followsOpeningParenthesis(line, end) -> EditorColorScheme.FUNCTION_NAME
                token.first().isUpperCase() -> EditorColorScheme.IDENTIFIER_NAME
                else -> normal
            }
            applyColor(index, end, color)
            index = end
            continue
        }

        if (current in OPERATOR_CHARACTERS) {
            applyColor(index, index + 1, EditorColorScheme.OPERATOR)
        }
        index += 1
    }
}

private fun findUnescaped(text: String, target: String, start: Int): Int {
    var index = start
    while (index <= text.length - target.length) {
        if (text[index] == '\\') {
            index += 2
        } else if (text.startsWith(target, index)) {
            return index
        } else {
            index += 1
        }
    }
    return -1
}

private fun followsOpeningParenthesis(text: String, from: Int): Boolean {
    var index = from
    while (index < text.length && text[index].isWhitespace()) index += 1
    return index < text.length && text[index] == '('
}

private const val OPERATOR_CHARACTERS = "+-*/%=<>!&|^~?:.@"
