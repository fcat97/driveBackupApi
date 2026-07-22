package dev.yellowbytes.libDriveBackupKtx.model

/** Thrown when the library is constructed with invalid arguments. */
class InitializationException(message: String) : Exception(message)

/** Thrown by data calls when interactive sign-in/consent is required. Call signIn(activity). */
class NotAuthorizedException(
    message: String = "Not authorized. Call signIn(activity) first.",
) : Exception(message)

/** Thrown when the user declines the sign-in or Drive-scope consent. */
class UserPermissionDeniedException(
    message: String = "User denied permission",
) : Exception(message)

/** Thrown when no signed-in user is available. */
class NoUserFoundException(
    message: String = "No user found",
) : Exception(message)
