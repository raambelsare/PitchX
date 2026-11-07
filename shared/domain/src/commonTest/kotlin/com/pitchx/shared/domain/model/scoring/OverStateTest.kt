package com.pitchx.shared.domain.model.scoring

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class OverStateTest {

    private fun completedDotOver(rules: MatchRules = MatchRules.STANDARD_LEATHER_BALL): OverState {
        var over = OverState(rules = rules)
        repeat(rules.ballsPerOver) {
            over = over.recordDelivery(DeliveryOutcome.Dot())
        }
        return over
    }

    // ----- Legal ball counting & Over completion -----

    @Test
    fun `dot ball increments legal ball count`() {
        val over = OverState().recordDelivery(DeliveryOutcome.Dot())
        assertEquals(1, over.legalBallCount)
        assertFalse(over.isOverComplete)
    }

    @Test
    fun `six legal deliveries complete a standard 6-ball over`() {
        val over = completedDotOver()
        assertEquals(6, over.legalBallCount)
        assertTrue(over.isOverComplete)
        assertEquals(0, over.remainingLegalBalls)
    }

    @Test
    fun `box cricket 5-ball over completes after 5 legal balls`() {
        val rules = MatchRules.BOX_CRICKET_5_BALLS
        val over = completedDotOver(rules)
        assertEquals(5, over.legalBallCount)
        assertTrue(over.isOverComplete)
        assertEquals(0, over.remainingLegalBalls)
    }

    @Test
    fun `box cricket 8-ball over completes after 8 legal balls`() {
        val rules = MatchRules.BOX_CRICKET_8_BALLS
        val over = completedDotOver(rules)
        assertEquals(8, over.legalBallCount)
        assertTrue(over.isOverComplete)
        assertEquals(0, over.remainingLegalBalls)
    }

    @Test
    fun `custom 4-ball over with 3 penalty runs respects custom config`() {
        val customRules = MatchRules(
            ballsPerOver = 4,
            widePenaltyRuns = 3,
            noBallPenaltyRuns = 3,
            hasFreeHitOnNoBall = true
        )
        var over = OverState(rules = customRules)
        over = over.recordDelivery(DeliveryOutcome.Wide(penaltyRuns = customRules.widePenaltyRuns))
        assertEquals(3, over.totalRunsConceded)
        assertEquals(0, over.legalBallCount)

        repeat(4) { over = over.recordDelivery(DeliveryOutcome.Dot()) }
        assertEquals(4, over.legalBallCount)
        assertTrue(over.isOverComplete)
    }

    // ----- Wides -----

    @Test
    fun `wide does NOT increment legal ball count`() {
        val over = OverState().recordDelivery(DeliveryOutcome.Wide())
        assertEquals(0, over.legalBallCount)
        assertFalse(over.isOverComplete)
    }

    @Test
    fun `wide concedes default penalty run`() {
        val over = OverState().recordDelivery(DeliveryOutcome.Wide(penaltyRuns = 1))
        assertEquals(1, over.totalRunsConceded)
    }

    @Test
    fun `box cricket wide concedes 2 penalty runs`() {
        val rules = MatchRules.BOX_CRICKET_5_BALLS
        val wide = DeliveryOutcome.Wide(penaltyRuns = rules.widePenaltyRuns)
        val over = OverState(rules = rules).recordDelivery(wide)
        assertEquals(2, over.totalRunsConceded)
    }

    @Test
    fun `wide plus byes or overthrows calculates correct runs conceded`() {
        val widePlusFour = DeliveryOutcome.Wide(penaltyRuns = 1, byesOrOverthrows = 4)
        val over = OverState().recordDelivery(widePlusFour)
        assertEquals(5, over.totalRunsConceded)
        assertEquals(0, over.legalBallCount)
    }

    // ----- No-balls -----

    @Test
    fun `no-ball concedes penalty run and triggers free hit in standard format`() {
        val over = OverState().recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 1))
        assertEquals(1, over.totalRunsConceded)
        assertEquals(0, over.legalBallCount)
        assertTrue(over.isNextBallFreeHit)
    }

    @Test
    fun `no-ball with bat runs calculates total bowler runs correctly`() {
        val noBallSix = DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 6)
        val over = OverState().recordDelivery(noBallSix)
        assertEquals(7, over.totalRunsConceded)
        assertEquals(0, over.legalBallCount)
    }

    @Test
    fun `no-ball with byes charges penalty to bowler but tracks total team runs`() {
        val noBallByes = DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 0, byesOrLegByes = 2)
        val over = OverState().recordDelivery(noBallByes)
        assertEquals(1, over.totalRunsConceded)
        assertEquals(3, noBallByes.totalTeamRuns)
    }

    @Test
    fun `no-ball with both bat runs and byes calculates team runs and bowler runs properly`() {
        val complexNoBall = DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 2, byesOrLegByes = 1)
        val over = OverState().recordDelivery(complexNoBall)
        assertEquals(3, over.totalRunsConceded) // 1 penalty + 2 bat runs
        assertEquals(4, complexNoBall.totalTeamRuns) // 1 penalty + 2 bat + 1 bye
    }

    @Test
    fun `box cricket without free hits does not set free hit flag`() {
        val rules = MatchRules.BOX_CRICKET_5_BALLS
        val over = OverState(rules = rules).recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 2))
        assertFalse(over.isNextBallFreeHit)
    }

    // ----- Free Hits & Dismissal Restrictions -----

    @Test
    fun `free hit remains active if bowler delivers another illegal ball`() {
        var over = OverState().recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 1))
        assertTrue(over.isNextBallFreeHit)

        over = over.recordDelivery(DeliveryOutcome.Wide(penaltyRuns = 1, isFreeHitDelivery = true))
        assertTrue(over.isNextBallFreeHit)
    }

    @Test
    fun `free hit is consumed after a legal delivery`() {
        var over = OverState().recordDelivery(DeliveryOutcome.NoBall(penaltyRuns = 1))
        assertTrue(over.isNextBallFreeHit)

        over = over.recordDelivery(DeliveryOutcome.Dot(isFreeHitDelivery = true))
        assertFalse(over.isNextBallFreeHit)
        assertEquals(1, over.legalBallCount)
    }

    @Test
    fun `bowled dismissal on free hit is forbidden by domain rules`() {
        assertFailsWith<IllegalArgumentException> {
            DeliveryOutcome.Wicket(type = WicketType.BOWLED, isFreeHitDelivery = true)
        }
    }

    @Test
    fun `caught dismissal on free hit is forbidden by domain rules`() {
        assertFailsWith<IllegalArgumentException> {
            DeliveryOutcome.Wicket(type = WicketType.CAUGHT, isFreeHitDelivery = true)
        }
    }

    @Test
    fun `lbw dismissal on free hit is forbidden by domain rules`() {
        assertFailsWith<IllegalArgumentException> {
            DeliveryOutcome.Wicket(type = WicketType.LBW, isFreeHitDelivery = true)
        }
    }

    @Test
    fun `stumped dismissal on free hit is forbidden by domain rules`() {
        assertFailsWith<IllegalArgumentException> {
            DeliveryOutcome.Wicket(type = WicketType.STUMPED, isFreeHitDelivery = true)
        }
    }

    @Test
    fun `hit wicket dismissal on free hit is forbidden by domain rules`() {
        assertFailsWith<IllegalArgumentException> {
            DeliveryOutcome.Wicket(type = WicketType.HIT_WICKET, isFreeHitDelivery = true)
        }
    }

    @Test
    fun `run-out dismissal on free hit is allowed`() {
        val runOutOnFreeHit = DeliveryOutcome.Wicket(
            type = WicketType.RUN_OUT,
            runsOffBat = 1,
            isFreeHitDelivery = true
        )
        val over = OverState().recordDelivery(runOutOnFreeHit)
        assertEquals(1, over.legalBallCount)
        assertEquals(1, over.totalRunsConceded)
    }

    @Test
    fun `obstructing the field dismissal on free hit is allowed`() {
        val obstructingOnFreeHit = DeliveryOutcome.Wicket(
            type = WicketType.OBSTRUCTING_THE_FIELD,
            isFreeHitDelivery = true
        )
        val over = OverState().recordDelivery(obstructingOnFreeHit)
        assertEquals(1, over.legalBallCount)
    }

    @Test
    fun `hit the ball twice dismissal on free hit is allowed`() {
        val hitBallTwiceOnFreeHit = DeliveryOutcome.Wicket(
            type = WicketType.HIT_THE_BALL_TWICE,
            isFreeHitDelivery = true
        )
        val over = OverState().recordDelivery(hitBallTwiceOnFreeHit)
        assertEquals(1, over.legalBallCount)
    }

    // ----- Penalty Runs -----

    @Test
    fun `umpire penalty runs add to conceded runs without counting as legal ball`() {
        val penalty = DeliveryOutcome.Penalty(penaltyRuns = 5)
        val over = OverState().recordDelivery(penalty)
        assertEquals(5, over.totalRunsConceded)
        assertEquals(0, over.legalBallCount)
    }

    // ----- Byes & Leg Byes -----

    @Test
    fun `byes are legal deliveries that do not credit runs against bowler`() {
        val over = OverState().recordDelivery(DeliveryOutcome.Bye(runs = 4))
        assertEquals(1, over.legalBallCount)
        assertEquals(0, over.totalRunsConceded)
    }

    @Test
    fun `leg byes are legal deliveries that do not credit runs against bowler`() {
        val over = OverState().recordDelivery(DeliveryOutcome.LegBye(runs = 3))
        assertEquals(1, over.legalBallCount)
        assertEquals(0, over.totalRunsConceded)
    }

    // ----- Maiden Overs -----

    @Test
    fun `all dot balls is a maiden over`() {
        val over = completedDotOver()
        assertTrue(over.isMaiden)
    }

    @Test
    fun `over with six byes is a maiden over for the bowler`() {
        var over = OverState()
        repeat(6) { over = over.recordDelivery(DeliveryOutcome.Bye(runs = 1)) }
        assertTrue(over.isOverComplete)
        assertEquals(0, over.totalRunsConceded)
        assertTrue(over.isMaiden)
    }

    @Test
    fun `wide breaks maiden over`() {
        var over = OverState().recordDelivery(DeliveryOutcome.Wide())
        repeat(6) { over = over.recordDelivery(DeliveryOutcome.Dot()) }
        assertTrue(over.isOverComplete)
        assertFalse(over.isMaiden)
    }

    @Test
    fun `no-ball breaks maiden over`() {
        var over = OverState().recordDelivery(DeliveryOutcome.NoBall())
        repeat(6) { over = over.recordDelivery(DeliveryOutcome.Dot()) }
        assertTrue(over.isOverComplete)
        assertFalse(over.isMaiden)
    }
}
