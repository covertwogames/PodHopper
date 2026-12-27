package au.com.shiftyjelly.pocketcasts.utils

import com.automattic.eventhorizon.DeviceType

enum class AppPlatform(
    val analyticsValue: DeviceType,
) {
    Automotive(
        analyticsValue = DeviceType.Car,
    ),
    Phone(
        analyticsValue = DeviceType.Phone,
    ),
    WearOs(
        analyticsValue = DeviceType.Watch,
    ),

    // PodHopper: the Android TV app. PodHopper sends no analytics, so this label is never read;
    // the phone's value stands in because the label set has no TV entry to rely on.
    Tv(
        analyticsValue = DeviceType.Phone,
    ),
}
