package io.github.yashkasera.alohomora.ui.components.jsonviewer

private const val PREVIEW_CHILDREN = 3

internal fun preview(
    node: JsonNode,
    tree: JsonTree,
): String {

    val children = tree.children[node.path] ?: return ""
    val isArray = node is JsonArrayNode

    val shown = children
        .take(PREVIEW_CHILDREN)
        .mapNotNull { path ->
            val child = tree.nodes[path] ?: return@mapNotNull null
            val value = when (child) {
                is JsonValueNode -> if (child.value is String) "\"${child.value}\"" else child.value.toString()
                is JsonObjectNode -> "{…}"
                is JsonArrayNode -> "[…]"
            }
            if (isArray) value else "\"${child.key}\": $value"
        }
        .joinToString(", ")
        .replace(Regex("\\s+"), " ")

    return if (children.size > PREVIEW_CHILDREN) "$shown, …" else shown
}
