package com.snainfotech.tagscout.data.lookup

import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.snainfotech.tagscout.data.auth.AuthReady
import kotlinx.coroutines.tasks.await

/** One product from the customer's sheet: its tag, and whatever else the sheet said. */
data class LookupRow(
    val epc: String,
    val fields: List<Pair<String, String>>
)

/**
 * Product details for the pilot, read straight from Firebase.
 *
 * SNA uploads the customer's sheet once with scripts/uploadLookup.js, which
 * writes one document per tag under companies/{id}/lookup_products/{EPC}.
 * The customer's phones only read: the rules let a member read their own
 * company's data and let nothing write, so the sheet can't be changed from a
 * phone and the customer never handles a file.
 *
 * Looked up one tag at a time rather than downloaded whole, so a scan costs a
 * single small read, and an in-memory cache makes re-scanning the same piece
 * free. Firestore's own cache covers a brief drop in signal.
 *
 * A stop-gap: once the customer's products are properly enrolled, this
 * collection and the screen above it can both go.
 */
class LookupRepository {

    private val firestore = FirebaseFirestore.getInstance()

    /** Tags already looked up this session, including ones known to be absent. */
    private val cache = mutableMapOf<String, LookupRow?>()

    /**
     * The details for one tag, or null when there's no row for it.
     *
     * A failure (no connection, not signed in) comes back as [Result.failure]
     * so the screen can tell "not in the list" apart from "couldn't check".
     */
    suspend fun find(epc: String): Result<LookupRow?> {
        val key = epc.trim().uppercase()
        if (key.isBlank()) return Result.success(null)
        if (cache.containsKey(key)) return Result.success(cache[key])

        return try {
            val companyId = AuthReady.awaitCompanyId()
                ?: return Result.failure(IllegalStateException("Not logged in"))
            val doc = firestore.collection("companies").document(companyId)
                .collection(LOOKUP_COLLECTION).document(key)
                .get().await()

            val row = if (!doc.exists()) {
                null
            } else {
                @Suppress("UNCHECKED_CAST")
                val raw = doc.get("fields") as? List<Map<String, Any?>> ?: emptyList()
                val fields = raw.mapNotNull { field ->
                    val label = field["l"]?.toString().orEmpty()
                    val value = field["v"]?.toString().orEmpty()
                    if (label.isBlank()) null else label to value
                }
                LookupRow(epc = key, fields = fields)
            }
            cache[key] = row
            Result.success(row)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** How many products SNA has uploaded, for the line at the top of the screen. */
    suspend fun count(): Result<Int> = try {
        val companyId = AuthReady.awaitCompanyId()
            ?: throw IllegalStateException("Not logged in")
        val snapshot = firestore.collection("companies").document(companyId)
            .collection(LOOKUP_COLLECTION)
            .count().get(AggregateSource.SERVER).await()
        Result.success(snapshot.count.toInt())
    } catch (e: Exception) {
        Result.failure(e)
    }

    private companion object {
        const val LOOKUP_COLLECTION = "lookup_products"
    }
}
