package io.github.vishalsng112.slatecam.core.common

object ClipNaming {
    private const val EXTENSION = ".mp4"
    private const val MAX_BASE_LENGTH = 100

    fun sanitize(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val base = if (trimmed.endsWith(EXTENSION, ignoreCase = true)) {
            trimmed.dropLast(EXTENSION.length)
        } else {
            trimmed
        }
        val clean = base.map { character ->
            if (character.isLetterOrDigit() ||
                character == ' ' ||
                character == '-' ||
                character == '_' ||
                character == '(' ||
                character == ')' ||
                character == '.'
            ) {
                character
            } else {
                '_'
            }
        }.joinToString("")
            .trim()
            .trim('.')
            .take(MAX_BASE_LENGTH)
            .trimEnd()
        if (clean.isEmpty()) return null
        return clean + EXTENSION
    }
}
