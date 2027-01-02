package ai.nasken.thoughtlog.data.model

/**
 * What a repository call that can fail gives back: the value, or a typed error. An exception
 * from the storage never crosses the repository line (README, "How errors reach the screen").
 */
sealed interface DataResult<out T> {
    data class Success<T>(val value: T) : DataResult<T>

    data class Failure(val error: DataError) : DataResult<Nothing>
}

/** Why a call failed. A small closed set; the network errors come with the API (task D5). */
enum class DataError {
    /** The phone could not read or write its own storage, for example because it is full. */
    Storage,
}
