package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.*

class ScoringEngineComprehensiveTest {

    private val rules = MatchRules.STANDARD_LEATHER_BALL
    private val battingTeam = TeamRoster(
        teamId = "team_bat",
        teamName = "Batting XI",
        squad = (1..11).map { "player_$it" },
        battingOrder = (1..11).map { "player_$it" }
    )
    private val bowlingTeam = TeamRoster(
        teamId = "team_bowl",
        teamName = "Bowling XI",
        squad = (12..22).map { "player_$it" },
        battingOrder = (12..22).map { "player_$it" }
    )

    private fun startInnings(): InningsState {
        val start = MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2")
        return ScoringEngine.initializeInnings(start, rules)
    }

    private fun withBowler(bowlerId: String = "player_12"): InningsState {
        val s = startInnings()
        val ev = MatchEvent.BowlerSelected("b1", 2L, 1001L, bowlerId)
        return (ScoringEngine.applyEvent(s, ev, rules, battingTeam) as ScoringResult.Success).value
    }

    // --- Legality Matrix: Legal ball x 8 wicket types ---
    @Test
    fun legality_legalBall_bowled() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.BOWLED, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_caught() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.CAUGHT, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_lbw() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.LBW, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_stumped() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.STUMPED, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_hitWicket() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.HIT_WICKET, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_runOut() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.RUN_OUT, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_obstructing() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.OBSTRUCTING_THE_FIELD, DeliveryOutcome.Dot(), false).isSuccess)
    @Test
    fun legality_legalBall_hitBallTwice() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.HIT_THE_BALL_TWICE, DeliveryOutcome.Dot(), false).isSuccess)

    // --- Legality Matrix: Wide x 8 wicket types (asserting exact ScoringError) ---
    @Test
    fun legality_wide_bowledForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.BOWLED, DeliveryOutcome.Wide(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.BOWLED, "Wide", false), res.error)
    }
    @Test
    fun legality_wide_caughtForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.CAUGHT, DeliveryOutcome.Wide(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.CAUGHT, "Wide", false), res.error)
    }
    @Test
    fun legality_wide_lbwForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.LBW, DeliveryOutcome.Wide(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.LBW, "Wide", false), res.error)
    }
    @Test
    fun legality_wide_stumpedAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.STUMPED, DeliveryOutcome.Wide(), false).isSuccess)
    @Test
    fun legality_wide_hitWicketAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.HIT_WICKET, DeliveryOutcome.Wide(), false).isSuccess)
    @Test
    fun legality_wide_runOutAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.RUN_OUT, DeliveryOutcome.Wide(), false).isSuccess)
    @Test
    fun legality_wide_obstructingAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.OBSTRUCTING_THE_FIELD, DeliveryOutcome.Wide(), false).isSuccess)
    @Test
    fun legality_wide_hitBallTwiceForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.HIT_THE_BALL_TWICE, DeliveryOutcome.Wide(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.HIT_THE_BALL_TWICE, "Wide", false), res.error)
    }

    // --- Legality Matrix: No-Ball x 8 wicket types (asserting exact ScoringError) ---
    @Test
    fun legality_noBall_bowledForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.BOWLED, DeliveryOutcome.NoBall(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.BOWLED, "NoBall", false), res.error)
    }
    @Test
    fun legality_noBall_caughtForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.CAUGHT, DeliveryOutcome.NoBall(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.CAUGHT, "NoBall", false), res.error)
    }
    @Test
    fun legality_noBall_lbwForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.LBW, DeliveryOutcome.NoBall(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.LBW, "NoBall", false), res.error)
    }
    @Test
    fun legality_noBall_stumpedForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.STUMPED, DeliveryOutcome.NoBall(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.STUMPED, "NoBall", false), res.error)
    }
    @Test
    fun legality_noBall_hitWicketForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.HIT_WICKET, DeliveryOutcome.NoBall(), false)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.HIT_WICKET, "NoBall", false), res.error)
    }
    @Test
    fun legality_noBall_runOutAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.RUN_OUT, DeliveryOutcome.NoBall(), false).isSuccess)
    @Test
    fun legality_noBall_obstructingAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.OBSTRUCTING_THE_FIELD, DeliveryOutcome.NoBall(), false).isSuccess)
    @Test
    fun legality_noBall_hitBallTwiceAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.HIT_THE_BALL_TWICE, DeliveryOutcome.NoBall(), false).isSuccess)

    // --- Legality Matrix: Free Hit x 8 wicket types (asserting exact ScoringError) ---
    @Test
    fun legality_freeHit_bowledForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.BOWLED, DeliveryOutcome.Dot(), true)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.BOWLED, "Dot", true), res.error)
    }
    @Test
    fun legality_freeHit_caughtForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.CAUGHT, DeliveryOutcome.Dot(), true)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.CAUGHT, "Dot", true), res.error)
    }
    @Test
    fun legality_freeHit_lbwForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.LBW, DeliveryOutcome.Dot(), true)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.LBW, "Dot", true), res.error)
    }
    @Test
    fun legality_freeHit_stumpedForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.STUMPED, DeliveryOutcome.Dot(), true)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.STUMPED, "Dot", true), res.error)
    }
    @Test
    fun legality_freeHit_hitWicketForbidden() {
        val res = ScoringEngine.validateDismissalLegality(WicketType.HIT_WICKET, DeliveryOutcome.Dot(), true)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.HIT_WICKET, "Dot", true), res.error)
    }
    @Test
    fun legality_freeHit_runOutAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.RUN_OUT, DeliveryOutcome.Dot(), true).isSuccess)
    @Test
    fun legality_freeHit_obstructingAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.OBSTRUCTING_THE_FIELD, DeliveryOutcome.Dot(), true).isSuccess)
    @Test
    fun legality_freeHit_hitBallTwiceAllowed() = assertTrue(ScoringEngine.validateDismissalLegality(WicketType.HIT_THE_BALL_TWICE, DeliveryOutcome.Dot(), true).isSuccess)

    // --- End-to-end applyEvent forbidden dismissal tests ---
    @Test
    fun applyEvent_forbiddenBowledOnWideFails() {
        val state = withBowler()
        val del = MatchEvent.Delivery(
            "del", 3L, 1002L, DeliveryOutcome.Wide(1),
            dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        val res = ScoringEngine.applyEvent(state, del, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.BOWLED, "Wide", false), res.error)
    }

    @Test
    fun applyEvent_forbiddenCaughtOnNoBallFails() {
        val state = withBowler()
        val del = MatchEvent.Delivery(
            "del", 3L, 1002L, DeliveryOutcome.NoBall(1),
            dismissal = DismissalDetails("player_1", WicketType.CAUGHT, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        val res = ScoringEngine.applyEvent(state, del, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.CAUGHT, "NoBall", false), res.error)
    }

    @Test
    fun applyEvent_forbiddenLbwOnFreeHitFails() {
        var state = withBowler()
        // Ball 1: No ball triggers free hit
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("nb", 3L, 1002L, DeliveryOutcome.NoBall(1)), rules, battingTeam) as ScoringResult.Success).value
        assertTrue(state.isFreeHitActive)

        // Ball 2: Attempt LBW on free hit
        val del = MatchEvent.Delivery(
            "lbw_fh", 4L, 1003L, DeliveryOutcome.Dot(),
            dismissal = DismissalDetails("player_1", WicketType.LBW, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        val res = ScoringEngine.applyEvent(state, del, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InvalidDismissalForDeliveryType(WicketType.LBW, "Dot", true), res.error)
    }

    // --- Placement Assertions for Bowled, Caught, LBW, Stumped, Obstructing (Mid-over & Last ball) ---
    private fun testDismissalPlacement(type: WicketType, isLastBall: Boolean) {
        var state = withBowler()
        if (isLastBall) {
            repeat(5) { i ->
                state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("d_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot()), rules, battingTeam) as ScoringResult.Success).value
            }
        }
        val del = MatchEvent.Delivery(
            "w", 10L, 1010L, DeliveryOutcome.Wicket(type),
            dismissal = DismissalDetails("player_1", type, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        state = (ScoringEngine.applyEvent(state, del, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), state.pendingAction)

        val nb = MatchEvent.NewBatter("nb3", 11L, 1015L, "player_3")
        val stateAfterNb = (ScoringEngine.applyEvent(state, nb, rules, battingTeam) as ScoringResult.Success).value

        if (!isLastBall) {
            // Mid-over: incoming batter takes strike at STRIKER_END, surviving batter stays at NON_STRIKER_END
            assertEquals("player_3", stateAfterNb.currentStrikerId)
            assertEquals("player_2", stateAfterNb.currentNonStrikerId)
            assertEquals(PendingAction.None, stateAfterNb.pendingAction)
        } else {
            // Last ball: over ends -> ends swap -> surviving batter (player_2) takes strike for next over, player_3 is non-striker
            assertEquals("player_2", stateAfterNb.currentStrikerId)
            assertEquals("player_3", stateAfterNb.currentNonStrikerId)
            assertEquals(PendingAction.BowlerSelectionRequired, stateAfterNb.pendingAction)
        }
    }

    @Test fun placement_bowled_midOver() = testDismissalPlacement(WicketType.BOWLED, false)
    @Test fun placement_bowled_lastBall() = testDismissalPlacement(WicketType.BOWLED, true)
    @Test fun placement_caught_midOver() = testDismissalPlacement(WicketType.CAUGHT, false)
    @Test fun placement_caught_lastBall() = testDismissalPlacement(WicketType.CAUGHT, true)
    @Test fun placement_lbw_midOver() = testDismissalPlacement(WicketType.LBW, false)
    @Test fun placement_lbw_lastBall() = testDismissalPlacement(WicketType.LBW, true)
    @Test fun placement_stumped_midOver() = testDismissalPlacement(WicketType.STUMPED, false)
    @Test fun placement_stumped_lastBall() = testDismissalPlacement(WicketType.STUMPED, true)
    @Test fun placement_obstructingField_midOver() = testDismissalPlacement(WicketType.OBSTRUCTING_THE_FIELD, false)
    @Test fun placement_obstructingField_lastBall() = testDismissalPlacement(WicketType.OBSTRUCTING_THE_FIELD, true)

    // --- Free Hit Over Progression Tests ---
    @Test
    fun freeHit_noBallAfterFiveLegalBallsDoesNotCompleteOverAndSameBowlerContinues() {
        var state = withBowler("player_12")
        repeat(5) { i ->
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("d_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot()), rules, battingTeam) as ScoringResult.Success).value
        }
        assertEquals(5, state.overState.legalBallCount)
        assertFalse(state.overState.isOverComplete)

        // 6th ball is a No-Ball!
        val nbDel = MatchEvent.Delivery("nb", 10L, 1010L, DeliveryOutcome.NoBall(1))
        state = (ScoringEngine.applyEvent(state, nbDel, rules, battingTeam) as ScoringResult.Success).value

        // Still over 1, 5 legal balls, over NOT complete, same bowler continues, free hit active!
        assertEquals(5, state.overState.legalBallCount)
        assertFalse(state.overState.isOverComplete)
        assertEquals("player_12", state.currentBowlerId)
        assertTrue(state.isFreeHitActive)
        assertEquals(PendingAction.None, state.pendingAction)

        // Wide on the free hit keeps free hit active and over still incomplete
        val wideDel = MatchEvent.Delivery("wide", 11L, 1011L, DeliveryOutcome.Wide(1))
        state = (ScoringEngine.applyEvent(state, wideDel, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(5, state.overState.legalBallCount)
        assertFalse(state.overState.isOverComplete)
        assertTrue(state.isFreeHitActive)

        // Legal delivery completes the 6th ball, completes over 1, consumes free hit!
        val legalDel = MatchEvent.Delivery("legal", 12L, 1012L, DeliveryOutcome.Dot())
        state = (ScoringEngine.applyEvent(state, legalDel, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(6, state.overState.legalBallCount)
        assertTrue(state.overState.isOverComplete)
        assertFalse(state.isFreeHitActive) // Consumed!
        assertEquals(PendingAction.BowlerSelectionRequired, state.pendingAction)
    }

    // --- Scoring Errors & Progression ---
    @Test
    fun error_newBatterRequiredBeforeNextDelivery() {
        var state = withBowler()
        val wicketDel = MatchEvent.Delivery(
            "w", 3L, 1002L, DeliveryOutcome.Wicket(WicketType.BOWLED),
            dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        state = (ScoringEngine.applyEvent(state, wicketDel, rules, battingTeam) as ScoringResult.Success).value

        val nextDel = MatchEvent.Delivery("d2", 4L, 1003L, DeliveryOutcome.Dot())
        val res = ScoringEngine.applyEvent(state, nextDel, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.NewBatterRequired, res.error)
    }

    @Test
    fun error_bowlerSelectionRequiredAtStartOfOver() {
        val state = startInnings()
        val del = MatchEvent.Delivery("d1", 2L, 1001L, DeliveryOutcome.Dot())
        val res = ScoringEngine.applyEvent(state, del, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BowlerSelectionRequired, res.error)
    }

    @Test
    fun error_consecutiveOverBySameBowlerForbidden() {
        var state = withBowler("player_12")
        repeat(6) { i ->
            val d = MatchEvent.Delivery("d_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot())
            state = (ScoringEngine.applyEvent(state, d, rules, battingTeam) as ScoringResult.Success).value
        }
        assertTrue(state.overState.isOverComplete)

        val b2 = MatchEvent.BowlerSelected("b2", 10L, 1010L, "player_12")
        val res = ScoringEngine.applyEvent(state, b2, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.ConsecutiveOverBySameBowler("player_12"), res.error)
    }

    @Test
    fun error_bowlerOverLimitExceeded() {
        val max1OverRules = rules.copy(maxOversPerBowler = 1)
        var state = ScoringEngine.initializeInnings(MatchEvent.InningsStarted("s", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"), max1OverRules)
        state = (ScoringEngine.applyEvent(state, MatchEvent.BowlerSelected("b1", 2L, 1001L, "player_12"), max1OverRules, battingTeam) as ScoringResult.Success).value

        repeat(6) { i ->
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("d_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot()), max1OverRules, battingTeam) as ScoringResult.Success).value
        }
        state = (ScoringEngine.applyEvent(state, MatchEvent.BowlerSelected("b2", 10L, 1010L, "player_13"), max1OverRules, battingTeam) as ScoringResult.Success).value
        repeat(6) { i ->
            state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("d2_$i", (11 + i).toLong(), 1011L + i, DeliveryOutcome.Dot()), max1OverRules, battingTeam) as ScoringResult.Success).value
        }
        val res = ScoringEngine.applyEvent(state, MatchEvent.BowlerSelected("b3", 20L, 1020L, "player_12"), max1OverRules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BowlerOverLimitExceeded("player_12", 1), res.error)
    }

    @Test
    fun error_newBatterNotInBattingTeamSquad() {
        var state = withBowler()
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("w", 3L, 1002L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)), rules, battingTeam) as ScoringResult.Success).value

        val res = ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb", 4L, 1003L, "stranger_99"), rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BatterNotInBattingTeam("stranger_99", battingTeam.teamId), res.error)
    }

    @Test
    fun error_newBatterAlreadyDismissed() {
        var state = withBowler()
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("w", 3L, 1002L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)), rules, battingTeam) as ScoringResult.Success).value

        val res = ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb", 4L, 1003L, "player_1"), rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BatterAlreadyDismissed("player_1"), res.error)
    }

    @Test
    fun error_newBatterAlreadyBatting() {
        var state = withBowler()
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("w", 3L, 1002L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)), rules, battingTeam) as ScoringResult.Success).value

        val res = ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb", 4L, 1003L, "player_2"), rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BatterAlreadyBatting("player_2"), res.error)
    }

    @Test
    fun error_inningsAlreadyCompleteRejectsNewEvent() {
        var state = withBowler()
        state = state.copy(isInningsComplete = true, completionReason = InningsEndReason.ALL_OUT)
        val res = ScoringEngine.applyEvent(state, MatchEvent.Delivery("d", 3L, 1002L, DeliveryOutcome.Dot()), rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.InningsAlreadyComplete(InningsEndReason.ALL_OUT), res.error)
    }

    // --- Retirement (Out and Not Out) ---
    @Test
    fun retirement_outIncrementsWicketsRequiresNewBatter() {
        var state = withBowler()
        val ret = MatchEvent.BatterRetired("r1", 3L, 1002L, "player_1", isOut = true)
        val res = ScoringEngine.applyEvent(state, ret, rules, battingTeam)
        assertTrue(res is ScoringResult.Success)
        val s = res.value
        assertEquals(1, s.wicketsFallen)
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), s.pendingAction)

        val nb = MatchEvent.NewBatter("nb3", 4L, 1003L, "player_3")
        val s2 = (ScoringEngine.applyEvent(s, nb, rules, battingTeam) as ScoringResult.Success).value
        assertEquals("player_3", s2.currentStrikerId)
        assertEquals(PendingAction.None, s2.pendingAction)
    }

    @Test
    fun retirement_notOutDoesNotIncrementWicketsRequiresNewBatter() {
        var state = withBowler()
        val ret = MatchEvent.BatterRetired("r1", 3L, 1002L, "player_2", isOut = false)
        val res = ScoringEngine.applyEvent(state, ret, rules, battingTeam)
        assertTrue(res is ScoringResult.Success)
        val s = res.value
        assertEquals(0, s.wicketsFallen)
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.NON_STRIKER_END), s.pendingAction)

        val nb = MatchEvent.NewBatter("nb3", 4L, 1003L, "player_3")
        val s2 = (ScoringEngine.applyEvent(s, nb, rules, battingTeam) as ScoringResult.Success).value
        assertEquals("player_3", s2.currentNonStrikerId)
    }

    @Test
    fun retirement_noEligibleBatterRemainingEndsInnings() {
        val threePlayerRoster = battingTeam.copy(squad = listOf("player_1", "player_2"))
        var state = withBowler()
        val ret = MatchEvent.BatterRetired("r1", 3L, 1002L, "player_1", isOut = false)
        val res = ScoringEngine.applyEvent(state, ret, rules, threePlayerRoster)
        assertTrue(res is ScoringResult.Success)
        val s = res.value
        assertTrue(s.isInningsComplete)
        assertEquals(InningsEndReason.NO_ELIGIBLE_BATTER_REMAINING, s.completionReason)
    }

    // --- Replay Failure & Undo ---
    @Test
    fun replayFailure_corruptEventStreamFailsCleanly() {
        val events = listOf(
            MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"),
            MatchEvent.Delivery("del_invalid", 2L, 1001L, DeliveryOutcome.Dot())
        )
        val res = ScoringEngine.deriveInningsState(events, rules, battingTeam)
        assertTrue(res is ScoringResult.Failure)
        assertEquals(ScoringError.BowlerSelectionRequired, res.error)
    }

    @Test
    fun undo_afterOverEndingBallRevertsToPreviousOver() {
        var state = withBowler("player_12")
        val events = mutableListOf<MatchEvent>(
            MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"),
            MatchEvent.BowlerSelected("b1", 2L, 1001L, "player_12")
        )
        repeat(6) { i ->
            val d = MatchEvent.Delivery("d_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot())
            events.add(d)
        }
        val sComplete = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(1, sComplete.overState.overNumber)
        assertTrue(sComplete.overState.isOverComplete)

        val toVoid = ScoringEngine.computeEventsToVoidForUndo(events)
        assertEquals(listOf("d_5"), toVoid)
        events.add(MatchEvent.EventVoided("v1", 10L, 1010L, "d_5"))

        val sUndone = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(5, sUndone.overState.legalBallCount)
        assertFalse(sUndone.overState.isOverComplete)
        assertEquals("player_12", sUndone.currentBowlerId)
    }

    // --- Stats, Partnerships, Run Rates ---
    @Test
    fun partnershipsAndFallOfWicketsTrackedAccurately() {
        var state = withBowler()
        state = (ScoringEngine.applyEvent(state, MatchEvent.Delivery("d1", 3L, 1002L, DeliveryOutcome.Runs(4), runsRan = 0), rules, battingTeam) as ScoringResult.Success).value
        assertEquals(4, state.currentPartnership.runs)
        assertEquals(1, state.currentPartnership.balls)

        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("w1", 4L, 1003L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)),
            rules,
            battingTeam
        ) as ScoringResult.Success).value

        assertEquals(1, state.fallOfWickets.size)
        assertEquals(FallOfWicket(1, 4, "player_1", 1, 2), state.fallOfWickets.first())
        assertEquals(1, state.completedPartnerships.size)
        assertEquals(4, state.completedPartnerships.first().runs)

        state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb", 5L, 1004L, "player_3"), rules, battingTeam) as ScoringResult.Success).value
        assertEquals(0, state.currentPartnership.runs)
        assertEquals(0, state.currentPartnership.balls)
    }

    @Test
    fun multiOverAccumulationAndProgressionAcrossThreeOvers() {
        val events = mutableListOf<MatchEvent>()
        events.add(MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"))
        var seq = 2L

        // Over 1: Bowler 12. 6 singles = 6 runs, 6 legal balls.
        events.add(MatchEvent.BowlerSelected("b1", seq++, 1000L + seq, "player_12"))
        repeat(6) {
            events.add(MatchEvent.Delivery("del_1_$it", seq++, 1000L + seq, DeliveryOutcome.Runs(1), runsRan = 1))
        }

        // Over 2: Bowler 13. 1 wide (+1 run), 6 dot balls = 1 run, 6 legal balls.
        events.add(MatchEvent.BowlerSelected("b2", seq++, 1000L + seq, "player_13"))
        events.add(MatchEvent.Delivery("del_2_w", seq++, 1000L + seq, DeliveryOutcome.Wide(1)))
        repeat(6) {
            events.add(MatchEvent.Delivery("del_2_$it", seq++, 1000L + seq, DeliveryOutcome.Dot()))
        }

        // Over 3: Bowler 12. 1 four (+4 runs), 5 dots = 4 runs, 6 legal balls.
        events.add(MatchEvent.BowlerSelected("b3", seq++, 1000L + seq, "player_12"))
        events.add(MatchEvent.Delivery("del_3_four", seq++, 1000L + seq, DeliveryOutcome.Runs(4), runsRan = 0))
        repeat(5) {
            events.add(MatchEvent.Delivery("del_3_$it", seq++, 1000L + seq, DeliveryOutcome.Dot()))
        }

        val res = ScoringEngine.deriveInningsState(events, rules, battingTeam)
        assertTrue(res is ScoringResult.Success)
        val s = res.value

        assertEquals(11, s.currentRuns) // 6 + 1 + 4 = 11 runs
        assertEquals(18, s.totalLegalDeliveries) // 3 complete overs = 18 balls
        assertEquals(3, s.overState.overNumber)
        assertTrue(s.overState.isOverComplete)
        assertEquals(PendingAction.BowlerSelectionRequired, s.pendingAction)
        assertEquals(1, s.extras.wides)
        assertEquals(11, s.extras.totalExtras + (s.currentRuns - s.extras.totalExtras))
    }
}
