package de.solvex.plansync.funktionen.partner

import de.solvex.plansync.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PartnerLinkPolicyTest {
    private val owner = "bestehende-gruppe"
    private val guest = "zweite-person"
    private val shared = PartnerLinkPolicy.Group(owner, setOf(owner, guest))

    @Test fun reversedRequestKeepsTheSameGroup() {
        assertEquals(owner, PartnerLinkPolicy.select(guest, owner, owner, owner, listOf(shared)))
        assertEquals(owner, PartnerLinkPolicy.select(owner, guest, owner, owner, listOf(shared)))
    }

    @Test fun reconnectAfterBothProfilesWereUnlinkedFindsTheFormerGroup() {
        assertEquals(owner, PartnerLinkPolicy.select(guest, owner, guest, owner, listOf(shared)))
        assertEquals(owner, PartnerLinkPolicy.select(owner, guest, owner, guest, listOf(shared)))
    }

    @Test fun activeSharedGroupWinsOverAnObsoleteSecondGroup() {
        val obsolete = PartnerLinkPolicy.Group(guest, shared.members)
        assertEquals(owner, PartnerLinkPolicy.select(guest, owner, owner, owner, listOf(shared, obsolete)))
    }

    @Test fun ambiguousFormerGroupsDoNotChooseAnArbitraryEmptyGroup() {
        val duplicate = PartnerLinkPolicy.Group(guest, shared.members)
        assertThrows(PartnerLinkFailure::class.java) {
            PartnerLinkPolicy.select(guest, owner, guest, owner, listOf(shared, duplicate))
        }
    }

    @Test fun aFormerEmptyMislinkCannotHideTheOnlyOccupiedSharedGroup() {
        val occupied = shared.copy(hasSchedules = true)
        val empty = PartnerLinkPolicy.Group(guest, shared.members)
        assertEquals(owner, PartnerLinkPolicy.select(guest, owner, guest, owner, listOf(occupied, empty)))
    }

    @Test fun firstConnectionKeepsTheAcceptingPersonsPlanAtItsCurrentPath() {
        assertEquals(owner, PartnerLinkPolicy.select(owner, guest, owner, guest, emptyList()))
    }

    @Test fun connectingAnotherPersonCannotReuseAnUnrelatedPartnership() {
        assertThrows(PartnerLinkFailure::class.java) {
            PartnerLinkPolicy.select(owner, guest, owner, guest,
                listOf(PartnerLinkPolicy.Group(owner, setOf(owner, "andere-person"))))
        }
    }

    @Test fun occupiedSourceCannotBeReplacedByAnotherGroup() {
        assertThrows(PartnerLinkFailure::class.java) { PartnerLinkPolicy.requireVisiblePlan(guest, owner, true) }
        PartnerLinkPolicy.requireVisiblePlan(owner, owner, true)
        PartnerLinkPolicy.requireVisiblePlan(guest, owner, false)
    }

    @Test fun staleAcceptanceCannotUndoAMoreRecentConnection() {
        assertThrows(PartnerLinkFailure::class.java) { PartnerLinkPolicy.requireCurrentRequest(guest, "neuere-gruppe", owner) }
        PartnerLinkPolicy.requireCurrentRequest(guest, guest, owner)
        PartnerLinkPolicy.requireCurrentRequest(guest, owner, owner)
    }

    @Test fun absentOrBlankProfileGroupUsesThePersonalPath() {
        assertEquals(guest, PartnerLinkPolicy.group(guest, null))
        assertEquals(guest, PartnerLinkPolicy.group(guest, ""))
        assertEquals(owner, PartnerLinkPolicy.group(guest, owner))
    }
}
