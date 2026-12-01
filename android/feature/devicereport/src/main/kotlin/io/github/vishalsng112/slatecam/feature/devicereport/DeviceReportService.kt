package io.github.vishalsng112.slatecam.feature.devicereport

import android.content.Context
import io.github.vishalsng112.slatecam.core.device.DeviceDatabaseRepository
import io.github.vishalsng112.slatecam.core.device.DeviceReportResult
import java.io.File


class DeviceReportService(private val context: Context) {

    private val repository = DeviceDatabaseRepository(context.applicationContext)

    fun runAndPersist(): File = repository.runReport(requireOptIn = false).latest

    fun runOptedInReport(): DeviceReportResult = repository.runReport(requireOptIn = false)

    companion object {
        const val FILE_NAME = DeviceDatabaseRepository.LATEST_REPORT_NAME
    }
}
