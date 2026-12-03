package de.solvex.plansync.service

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.google.firebase.auth.FirebaseAuth
import de.solvex.plansync.widget.WearSnapshotStore

class WearDataService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.dataItem.uri.path != "/plansync/session") return@forEach
            when (event.type) {
                DataEvent.TYPE_CHANGED -> WearSnapshotStore.applyPhoneSnapshot(
                    this, DataMapItem.fromDataItem(event.dataItem).dataMap, FirebaseAuth.getInstance().currentUser?.uid,
                )
                DataEvent.TYPE_DELETED -> WearSnapshotStore.clearPhoneSnapshot(this)
            }
        }
    }
}
