package io.github.jhuebel.homeshelf.ui

import io.github.jhuebel.homeshelf.data.AbsClient
import io.github.jhuebel.homeshelf.data.ApiError

/** Plain-language text for an error. */
fun describe(e: ApiError): String = when (e) {
    ApiError.NoAddress -> "Enter a server address."
    ApiError.Unreachable -> "Could not reach the server."
    ApiError.NotAudiobookshelf -> "That address is not an Audiobookshelf server."
    ApiError.ServerTooOld -> "Audiobookshelf ${AbsClient.MIN_SERVER} or newer is needed."
    ApiError.BadCredentials -> "Wrong user name or password."
    ApiError.RateLimited -> "Too many attempts. Try again later."
    ApiError.Expired -> "Your sign-in has expired. Please sign in again."
    ApiError.NoAccount -> "That user is no longer saved."
    ApiError.PinFormat -> "A PIN is four digits."
    is ApiError.BadPin -> if (e.waitSeconds > 0) "Wrong PIN. Wait ${e.waitSeconds} seconds." else "Wrong PIN."
    is ApiError.PinLocked -> "Too many wrong PINs. Try again in ${e.waitSeconds} seconds."
    else -> "Something went wrong (${e.message})."
}
