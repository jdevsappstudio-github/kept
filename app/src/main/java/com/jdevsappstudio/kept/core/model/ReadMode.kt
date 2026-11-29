package com.jdevsappstudio.kept.core.model

/**
 * H78: how the person asked Kept to read their saves. Separate from Cloud help (Ask, Fill in), which never changes
 * how saves are read. Null (installs from before the choice, or a skipped one) keeps the old routing.
 */
enum class ReadMode {
    /** On-device only: never falls back to the cloud by itself. */
    PHONE,
    /** Picking it is the consent to send saves to Google. */
    CLOUD,
    /** No save is sent to be read. */
    HAND,
}
