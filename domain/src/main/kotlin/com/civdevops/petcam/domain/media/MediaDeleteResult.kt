package com.civdevops.petcam.domain.media

sealed interface MediaDeleteResult {

    data object Deleted : MediaDeleteResult

    data object NotFound : MediaDeleteResult

    /** The platform refused: the item belongs to another app or access was revoked. */
    data object NotPermitted : MediaDeleteResult
    data object Failed : MediaDeleteResult
}