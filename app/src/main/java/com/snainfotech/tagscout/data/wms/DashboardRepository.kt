package com.snainfotech.tagscout.data.wms

import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.snainfotech.tagscout.data.auth.AuthReady
import com.snainfotech.tagscout.data.config.UnitStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** One line of the "where the stock sits" list. */
data class LocationTotal(val name: String, val quantity: Int)

/** One column of the inward/outward chart. */
data class DayFlow(val label: String, val inward: Int, val outward: Int)

/** Everything the Home dashboard shows, as of [loadedAtMillis]. */
data class DashboardSummary(
    val onHand: Int = 0,
    val sold: Int = 0,
    val productsInStock: Int = 0,
    val productsInCatalog: Int = 0,
    val locations: List<LocationTotal> = emptyList(),
    /** Oldest day first, ending today. */
    val flow: List<DayFlow> = emptyList(),
    val loadedAtMillis: Long = 0L
)

/**
 * The figures behind the Home dashboard, matching the web Overview.
 *
 * Deliberately cheap: the per-SKU totals the server already maintains in
 * /inventory_sku/ carry the stock on hand and its breakdown by location, so
 * one small collection read replaces counting thousands of unit documents.
 * Only the sold tally and the catalog size need their own count queries, and
 * those are server-side counts that never download the documents.
 *
 * Read-only. Nothing here writes, so it is safe for every role.
 */
class DashboardRepository(
    private val inventoryRepository: InventoryRepository = InventoryRepository(),
    private val warehouseRepository: WarehouseRepository = WarehouseRepository()
) {

    private val firestore = FirebaseFirestore.getInstance()

    private companion object {
        const val FLOW_DAYS = 7
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }

    private suspend fun companyDoc() = AuthReady.awaitCompanyId()?.let {
        firestore.collection("companies").document(it)
    }

    /** Loads the whole summary, running the independent queries together. */
    suspend fun load(): Result<DashboardSummary> = try {
        coroutineScope {
            val company = companyDoc() ?: throw IllegalStateException("Not logged in")

            val aggregatesJob = async { inventoryRepository.getAllSkuAggregates().getOrDefault(emptyList()) }
            val warehousesJob = async { warehouseRepository.getWarehouses().getOrDefault(emptyList()) }
            val soldJob = async {
                company.collection("inventory_units")
                    .whereEqualTo("status", UnitStatus.SOLD.key)
                    .count().get(AggregateSource.SERVER).await().count.toInt()
            }
            val catalogJob = async {
                company.collection("products")
                    .count().get(AggregateSource.SERVER).await().count.toInt()
            }

            // Inward and outward for the last week, counted on the server so
            // the movement documents are never downloaded.
            val dayStarts = (FLOW_DAYS - 1 downTo 0).map { back ->
                Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -back)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.time
            }
            val dayLabel = SimpleDateFormat("EEE", Locale.getDefault())
            val movements = company.collection("movements")
            val flowJobs = dayStarts.mapIndexed { index, dayStart ->
                val dayEnd = if (index + 1 < dayStarts.size) dayStarts[index + 1] else Date(dayStart.time + DAY_MILLIS)
                async {
                    suspend fun countOf(type: String) = movements
                        .whereEqualTo("type", type)
                        .whereGreaterThanOrEqualTo("timestamp", Timestamp(dayStart))
                        .whereLessThan("timestamp", Timestamp(dayEnd))
                        .count().get(AggregateSource.SERVER).await().count.toInt()
                    DayFlow(
                        label = dayLabel.format(dayStart),
                        inward = countOf("inward"),
                        outward = countOf("outward")
                    )
                }
            }

            val aggregates = aggregatesJob.await()
            val warehouseNames = warehousesJob.await().associate { it.id to it.name }

            // byLocation keys are "warehouseId/binCode"; the dashboard only
            // needs the warehouse, so everything in one store adds up.
            val perWarehouse = mutableMapOf<String, Int>()
            for (aggregate in aggregates) {
                for ((key, quantity) in aggregate.byLocation) {
                    val warehouseId = key.substringBefore('/')
                    perWarehouse[warehouseId] = (perWarehouse[warehouseId] ?: 0) + quantity
                }
            }

            DashboardSummary(
                onHand = aggregates.sumOf { it.totalQuantity },
                sold = soldJob.await(),
                productsInStock = aggregates.count { it.totalQuantity > 0 },
                productsInCatalog = catalogJob.await(),
                locations = perWarehouse.entries
                    .map { LocationTotal(warehouseNames[it.key] ?: "Unknown", it.value) }
                    .sortedByDescending { it.quantity },
                // The chart needs a composite index on movements (type +
                // timestamp). If it isn't deployed yet, drop the chart rather
                // than lose the whole dashboard.
                flow = try {
                    flowJobs.map { it.await() }
                } catch (e: Exception) {
                    emptyList()
                },
                loadedAtMillis = System.currentTimeMillis()
            ).let { Result.success(it) }
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
