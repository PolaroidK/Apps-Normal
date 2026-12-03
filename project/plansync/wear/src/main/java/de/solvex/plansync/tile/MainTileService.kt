package de.solvex.plansync.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.Typography.BODY_SMALL
import androidx.wear.protolayout.material3.Typography.TITLE_SMALL
import androidx.wear.protolayout.material3.Typography.LABEL_SMALL
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.MoreExecutors
import de.solvex.plansync.widget.WearSnapshotRefresh
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tooling.preview.devices.WearDevices
import de.solvex.plansync.widget.WearSnapshotStore
import de.solvex.plansync.widget.WearShiftSnapshot
import de.solvex.plansync.widget.WearScheduleSnapshot
import de.solvex.plansync.widget.WearTileSchedule
import de.solvex.plansync.widget.WearSnapshotStore.toDisplay
import java.time.Instant
import java.time.ZoneId
import de.solvex.plansync.presentation.MainActivity
import com.google.common.util.concurrent.ListenableFuture
import androidx.wear.protolayout.types.argb

private const val RESOURCES_VERSION = "0"
private const val ACCENT_COLOR = 0xFFF4B183.toInt()

class MainTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        Futures.transform(WearSnapshotRefresh.refresh(this), { tile(requestParams, this) }, MoreExecutors.directExecutor())

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        Futures.immediateFuture(resources(requestParams))
}

private fun resources(requestParams: ResourcesRequest): Resources {
    return Resources.Builder()
        .setVersion(RESOURCES_VERSION)
        .build()
}

internal fun tile(
    requestParams: RequestBuilders.TileRequest,
    context: Context,
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): TileBuilders.Tile {
    val snapshot = WearSnapshotStore.read(context)
    val timeline = TimelineBuilders.Timeline.Builder()
        .addTimelineEntry(TimelineBuilders.TimelineEntry.Builder()
            .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(tileLayout(requestParams, context, WearScheduleSnapshot(), now)).build())
            .build())
    WearTileSchedule.frames(snapshot, now, zone).forEach { frame ->
        timeline.addTimelineEntry(TimelineBuilders.TimelineEntry.Builder()
            .setValidity(TimelineBuilders.TimeInterval.Builder().setStartMillis(frame.startMillis).setEndMillis(frame.endMillis).build())
            .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(tileLayout(requestParams, context, snapshot, Instant.ofEpochMilli(frame.startMillis))).build())
            .build())
    }
    return TileBuilders.Tile.Builder()
        .setResourcesVersion(RESOURCES_VERSION)
        .setFreshnessIntervalMillis(WearTileSchedule.FRESHNESS_MILLIS)
        .setTileTimeline(timeline.build())
        .build()
}

private fun tileLayout(
    requestParams: RequestBuilders.TileRequest,
    context: Context,
    snapshot: WearScheduleSnapshot,
    at: Instant,
): LayoutElementBuilders.LayoutElement {
    val myShift = snapshot.upcoming(true, at)?.toDisplay()
    val partnerShift = snapshot.upcoming(false, at)?.toDisplay()
    val userName = snapshot.userName
    val partnerName = snapshot.partnerName
    return materialScope(context, requestParams.deviceConfiguration) {
                    LayoutElementBuilders.Box.Builder()
                        .setModifiers(launchActivityClickable(context))
                        .addContent(
                            primaryLayout(
                                mainSlot = {
                                    LayoutElementBuilders.Column.Builder()
                                        .addContent(
                                            text(
                                                "PlanSync".layoutString,
                                                typography = TITLE_SMALL,
                                            )
                                        )
                                        .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
                                        .addContent(shiftRow(userName, myShift))
                                        .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
                                        .addContent(shiftRow(partnerName, partnerShift))
                                        .build()
                                }
                            )
                        )
                        .build()
                }
}


private fun launchActivityClickable(context: Context): ModifiersBuilders.Modifiers {
    return ModifiersBuilders.Modifiers.Builder()
        .setClickable(
            ModifiersBuilders.Clickable.Builder()
                .setId("launch_main")
                .setOnClick(
                    ActionBuilders.LaunchAction.Builder()
                        .setAndroidActivity(
                            ActionBuilders.AndroidActivity.Builder()
                                .setClassName(MainActivity::class.java.name)
                                .setPackageName(context.packageName)
                                .build()
                        )
                        .build()
                )
                .build()
        )
        .build()
}

private fun androidx.wear.protolayout.material3.MaterialScope.shiftRow(
    label: String,
    shift: WearShiftSnapshot?
): LayoutElementBuilders.LayoutElement {
    val displayLabel = label.ifBlank { "Partner" }.uppercase()
    return LayoutElementBuilders.Column.Builder()
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .addContent(
            text(
                displayLabel.layoutString,
                typography = LABEL_SMALL,
                color = ACCENT_COLOR.argb,
            )
        )
        .addContent(
            if (shift != null) {
                val info = buildString {
                    append(shift.type)
                    if (shift.emergencyDuty) append(" (N)")
                    if (shift.homeOffice) append(" (HO)")
                }
                LayoutElementBuilders.Column.Builder()
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(
                        text(
                            info.layoutString,
                            typography = BODY_SMALL,
                        )
                    )
                    .addContent(
                        text(
                            shift.timeText.layoutString,
                            typography = BODY_SMALL,
                            color = 0xFFD7CCC8.toInt().argb,
                        )
                    )
                    .build()
            } else {
                text(
                    "Keine Schicht".layoutString,
                    typography = BODY_SMALL,
                    color = 0xFF7A6F64.toInt().argb,
                )
            }
        )
        .build()
}

@Preview(device = WearDevices.SMALL_ROUND)
@Preview(device = WearDevices.LARGE_ROUND)
fun tilePreview(context: Context) = TilePreviewData(::resources) {
    tile(it, context)
}
