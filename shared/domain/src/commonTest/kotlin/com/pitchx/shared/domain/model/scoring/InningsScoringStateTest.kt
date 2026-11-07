package com.pitchx.shared.domain.model.scoring

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InningsScoringStateTest {

    @Test
    fun `no-ball on the last ball of an over carries free hit across over boundary to new bowler`() {
        var innings = InningsScoringState()
        // Bowl 5 legal dots
        repeat(5) {
            innings = innings.recordDelivery(DeliveryOutcome.Dot())
        }
        assertEquals(5, innings.currentOver.legalBallCount)
        assertFalse(innings.isFreeHitActive)

        // 6th attempt is a No-Ball (illegal delivery, does not finish the 6 legal balls)
        innings = innings.recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 1))
        assertEquals(5, innings.currentOver.legalBallCount)
        assertTrue(innings.isFreeHitActive)

        // 6th ball is legally completed on the free hit
        innings = innings.recordDelivery(DeliveryOutcome.Dot(isFreeHitDelivery = true))
        // Now over 1 is complete! Free hit was consumed on that legal ball
        assertEquals(1, innings.completedOvers.size)
        assertFalse(innings.isFreeHitActive)
    }

    @Test
    fun `no-ball bowled as the final delivery of completed over transfers free hit to next over`() {
        var innings = InningsScoringState()
        // Bowl 5 legal dots
        repeat(5) {
            innings = innings.recordDelivery(DeliveryOutcome.Dot())
        }
        // 6th ball attempt: Bowler bowls a no-ball
        innings = innings.recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 1))
        assertTrue(innings.isFreeHitActive)

        // Now bowler bowls wide on the free hit (still ball 6)
        innings = innings.recordDelivery(DeliveryOutcome.Wide(isFreeHitDelivery = true))
        assertTrue(innings.isFreeHitActive)

        // Bowler bowls legal dot: over 1 finishes!
        innings = innings.recordDelivery(DeliveryOutcome.Dot(isFreeHitDelivery = true))
        assertEquals(1, innings.completedOvers.size)
        assertFalse(innings.isFreeHitActive)
        assertEquals(2, innings.currentOver.overNumber)
    }

    @Test
    fun `free hit remains active across overs if next bowler delivers illegal ball`() {
        var innings = InningsScoringState()
        repeat(5) { innings = innings.recordDelivery(DeliveryOutcome.Dot()) }
        innings = innings.recordDelivery(DeliveryOutcome.NoBall())
        assertTrue(innings.isFreeHitActive)

        // Suppose 6th legal delivery is a Run Out (legal ball):
        innings = innings.recordDelivery(DeliveryOutcome.Wicket(type = WicketType.RUN_OUT, isFreeHitDelivery = true))
        // Over 1 complete
        assertEquals(1, innings.completedOvers.size)
        assertEquals(2, innings.currentOver.overNumber)
    }

    @Test
    fun `total runs and total legal balls accumulate accurately across multiple completed overs`() {
        var innings = InningsScoringState()
        // Over 1: 6 singles = 6 runs, 6 balls
        repeat(6) { innings = innings.recordDelivery(DeliveryOutcome.Runs(1)) }
        assertEquals(1, innings.completedOvers.size)
        assertEquals(6, innings.totalRuns)
        assertEquals(6, innings.totalLegalBalls)

        // Over 2: 1 wide (+1 run), 6 dot balls = 1 run, 6 balls
        innings = innings.recordDelivery(DeliveryOutcome.Wide(penaltyRuns = 1))
        repeat(6) { innings = innings.recordDelivery(DeliveryOutcome.Dot()) }
        assertEquals(2, innings.completedOvers.size)
        assertEquals(7, innings.totalRuns)
        assertEquals(12, innings.totalLegalBalls)
    }
}
