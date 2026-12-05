package com.vaultos.app.viewer

import com.vaultos.app.data.VaultItem
import com.vaultos.app.viewer.source.ContentSourceResolution

/**
 * Immutable handoff from item selection to a future native viewer.
 *
 * The host resolves classification and source access once, then passes this
 * request to the renderer. Individual viewers must not reinterpret originalUri
 * or independently resolve archived paths.
 */
data class ViewerLaunchRequest(
    val item: VaultItem,
    val route: ViewerRoute,
    val source: ContentSourceResolution
)

sealed interface ViewerLaunchResult {
    val route: ViewerRoute
    val source: ContentSourceResolution

    data class Ready(val request: ViewerLaunchRequest) : ViewerLaunchResult {
        override val route: ViewerRoute get() = request.route
        override val source: ContentSourceResolution get() = request.source
    }

    data class ReviewRequired(
        override val route: ViewerRoute,
        override val source: ContentSourceResolution,
        val reason: String
    ) : ViewerLaunchResult

    data class Unavailable(
        override val route: ViewerRoute,
        override val source: ContentSourceResolution,
        val reason: String
    ) : ViewerLaunchResult

    data class Unsupported(
        override val route: ViewerRoute,
        override val source: ContentSourceResolution,
        val reason: String
    ) : ViewerLaunchResult

    data class Blocked(
        override val route: ViewerRoute,
        override val source: ContentSourceResolution,
        val reason: String
    ) : ViewerLaunchResult
}

/** Resolves a single, typed viewer request without opening or mutating payload bytes. */
object ViewerLaunchResolver {
    fun resolve(item: VaultItem, source: ContentSourceResolution): ViewerLaunchResult {
        val route = ViewerRouteResolver.resolve(item)
        if (route == ViewerRoute.REVIEW_REQUIRED) {
            return ViewerLaunchResult.ReviewRequired(
                route,
                source,
                "Classification evidence needs review"
            )
        }
        if (route == ViewerRoute.SOURCE_UNAVAILABLE) {
            return ViewerLaunchResult.Unavailable(
                route,
                source,
                source.failureReason("No readable payload source is recorded")
            )
        }

        return when (source) {
            is ContentSourceResolution.PrivateCopy,
            is ContentSourceResolution.DeviceFile,
            is ContentSourceResolution.ContentProvider ->
                ViewerLaunchResult.Ready(ViewerLaunchRequest(item, route, source))

            is ContentSourceResolution.MetadataOnly ->
                if (route == ViewerRoute.LINK) {
                    ViewerLaunchResult.Ready(ViewerLaunchRequest(item, route, source))
                } else {
                    ViewerLaunchResult.Unavailable(route, source, source.reason)
                }

            is ContentSourceResolution.Missing ->
                ViewerLaunchResult.Unavailable(route, source, source.reason)

            is ContentSourceResolution.Unsafe ->
                ViewerLaunchResult.Blocked(route, source, source.reason)

            is ContentSourceResolution.Unsupported ->
                ViewerLaunchResult.Unsupported(
                    route,
                    source,
                    "Unsupported URI scheme: ${source.scheme ?: "none"}"
                )
        }
    }

    private fun ContentSourceResolution.failureReason(fallback: String): String = when (this) {
        is ContentSourceResolution.Missing -> reason
        is ContentSourceResolution.Unsafe -> reason
        is ContentSourceResolution.Unsupported -> "Unsupported URI scheme: ${scheme ?: "none"}"
        is ContentSourceResolution.MetadataOnly -> reason
        else -> fallback
    }
}

/** Short, truthful source/provenance status for the item detail surface. */
fun ViewerLaunchResult.statusLabel(): String {
    val sourceLabel = when (val resolved = source) {
        is ContentSourceResolution.PrivateCopy -> "Preserved private copy · stored in VaultOS"
        is ContentSourceResolution.DeviceFile -> "Device file reference · original remains outside VaultOS"
        is ContentSourceResolution.ContentProvider -> "Device reference · access is controlled by its provider"
        is ContentSourceResolution.MetadataOnly -> "Metadata only · no local payload"
        is ContentSourceResolution.Missing -> "Source unavailable · ${resolved.reason}"
        is ContentSourceResolution.Unsafe -> "Blocked as unsafe · ${resolved.reason}"
        is ContentSourceResolution.Unsupported -> "Unsupported source · ${resolved.scheme ?: "unknown scheme"}"
    }

    return when (this) {
        is ViewerLaunchResult.Ready -> sourceLabel
        is ViewerLaunchResult.ReviewRequired -> "$sourceLabel · $reason"
        is ViewerLaunchResult.Unavailable ->
            if (source is ContentSourceResolution.Missing && sourceLabel.endsWith(reason)) sourceLabel
            else "$sourceLabel · $reason"
        is ViewerLaunchResult.Unsupported ->
            if (source is ContentSourceResolution.Unsupported) sourceLabel else "$sourceLabel · $reason"
        is ViewerLaunchResult.Blocked ->
            if (source is ContentSourceResolution.Unsafe) sourceLabel else "$sourceLabel · $reason"
    }
}
