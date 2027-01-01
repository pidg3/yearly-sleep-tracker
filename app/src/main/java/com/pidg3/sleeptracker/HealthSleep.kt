package com.pidg3.sleeptracker

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId

const val OURA_PACKAGE = "com.ouraring.oura"

private val NOT_ASLEEP = setOf(
    SleepSessionRecord.STAGE_TYPE_AWAKE,
    SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
    SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
)

/** Reads Oura's sleep out of Health Connect. */
class HealthSleep(private val context: Context) {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    fun isAvailable() =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    /** Sleep is required. Background and history are extras that not every phone supports. */
    fun permissionsToRequest(): Set<String> = buildSet {
        add(READ_SLEEP)
        if (supports(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)) {
            add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
        }
        if (supports(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)) {
            add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
    }

    suspend fun grantedPermissions(): Set<String> =
        client.permissionController.getGrantedPermissions()

    /** True if the phone can share data older than 30 days but hasn't been allowed to. */
    suspend fun isHistoryBlocked(): Boolean =
        supports(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) &&
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY !in grantedPermissions()

    /** Updates the stored totals. Returns false if Oura has written no sleep in the period read. */
    suspend fun sync(store: SleepStore): Boolean {
        val zone = ZoneId.systemDefault()
        val hasHistory =
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in grantedPermissions()
        val today = LocalDate.now(zone)
        val firstDay = firstDayToRead(today, store.lastSync(hasHistory), hasHistory)

        val records = mutableListOf<SleepSessionRecord>()
        var pageToken: String? = null
        do {
            val page = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.after(firstDay.atStartOfDay(zone).toInstant()),
                    pageSize = 200,
                    pageToken = pageToken,
                ),
            )
            records += page.records
            pageToken = page.pageToken
        } while (!pageToken.isNullOrEmpty())

        // Other apps can write their own version of the same night, so only trust Oura's.
        val periods = records
            .filter { it.metadata.dataOrigin.packageName == OURA_PACKAGE }
            .map { it.toPeriod(zone) }
        // The first day or so may be cut off by the read window, so don't store it.
        store.save(sleepPerDay(periods).filterKeys { it >= firstDay.plusDays(2) })
        if (periods.isNotEmpty()) store.setLastSync(hasHistory, today)
        return periods.isNotEmpty()
    }

    private fun supports(feature: Int) =
        client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    companion object {
        val READ_SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        const val READ_IN_BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    }
}

private fun SleepSessionRecord.toPeriod(zone: ZoneId) = SleepPeriod(
    end = endTime,
    offset = endZoneOffset ?: zone.rules.getOffset(endTime),
    asleep = if (stages.isEmpty()) {
        listOf(Span(startTime, endTime))
    } else {
        stages.filter { it.stage !in NOT_ASLEEP }.map { Span(it.startTime, it.endTime) }
    },
)
