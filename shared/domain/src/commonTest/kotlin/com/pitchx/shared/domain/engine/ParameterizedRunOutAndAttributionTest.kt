package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.*

class ParameterizedRunOutAndAttributionTest {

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

    private fun createInnings(lastBallOfOver: Boolean): InningsState {
        val startEvent = MatchEvent.InningsStarted(
            id = "start",
            sequenceNumber = 1L,
            timestampEpochMs = 1000L,
            inningsNumber = 1,
            battingTeamId = battingTeam.teamId,
            bowlingTeamId = bowlingTeam.teamId,
            strikerId = "player_1",
            nonStrikerId = "player_2"
        )
        var state = ScoringEngine.initializeInnings(startEvent, rules)
        val bowlerEvent = MatchEvent.BowlerSelected("b1", 2L, 1001L, "player_12")
        state = (ScoringEngine.applyEvent(state, bowlerEvent, rules, battingTeam) as ScoringResult.Success).value

        if (lastBallOfOver) {
            repeat(5) { i ->
                val d = MatchEvent.Delivery("dot_$i", (3 + i).toLong(), 1002L + i, DeliveryOutcome.Dot())
                state = (ScoringEngine.applyEvent(state, d, rules, battingTeam) as ScoringResult.Success).value
            }
        }
        return state
    }

    private fun executeRunOutCase(runsRan: Int, dismissedBatter: String, brokenEnd: PitchEnd, isLastBall: Boolean) {
        val initialState = createInnings(isLastBall)

        val deliveryEvent = MatchEvent.Delivery(
            id = "del_ro",
            sequenceNumber = 10L,
            timestampEpochMs = 2000L,
            outcome = DeliveryOutcome.Runs(runsRan),
            runsRan = runsRan,
            dismissal = DismissalDetails(
                dismissedBatterId = dismissedBatter,
                type = WicketType.RUN_OUT,
                dismissedAtEnd = brokenEnd
            )
        )

        val res = ScoringEngine.applyEvent(initialState, deliveryEvent, rules, battingTeam)
        assertTrue(res is ScoringResult.Success, "Run out must always be valid for any end and any runsRan")
        val stateAfterDel = res.value

        assertEquals(runsRan, stateAfterDel.currentRuns)
        assertEquals(1, stateAfterDel.wicketsFallen)
        assertEquals(PendingAction.NewBatterRequired(brokenEnd), stateAfterDel.pendingAction)

        // Survivor placement before over end:
        // Broken end is brokenEnd -> new batter will enter at brokenEnd.
        // Survivor is at opposite end!
        val survivorBatterId = if (dismissedBatter == "player_1") "player_2" else "player_1"
        val survivorEnd = brokenEnd.opposite()

        val newBatterEvent = MatchEvent.NewBatter("nb", 11L, 2005L, "player_3")
        val nbRes = ScoringEngine.applyEvent(stateAfterDel, newBatterEvent, rules, battingTeam)
        assertTrue(nbRes is ScoringResult.Success)
        val finalState = nbRes.value

        // Check placement after NewBatter (and possible over end swap)
        val expectedStriker: String
        val expectedNonStriker: String
        if (!isLastBall) {
            if (brokenEnd == PitchEnd.STRIKER_END) {
                expectedStriker = "player_3"
                expectedNonStriker = survivorBatterId
            } else {
                expectedStriker = survivorBatterId
                expectedNonStriker = "player_3"
            }
            assertEquals(PendingAction.None, finalState.pendingAction)
        } else {
            // Over end swaps ends!
            if (brokenEnd == PitchEnd.STRIKER_END) {
                // New batter entered at striker end -> over swap moves them to non-striker
                expectedStriker = survivorBatterId
                expectedNonStriker = "player_3"
            } else {
                expectedStriker = "player_3"
                expectedNonStriker = survivorBatterId
            }
            assertEquals(PendingAction.BowlerSelectionRequired, finalState.pendingAction)
        }

        assertEquals(expectedStriker, finalState.currentStrikerId)
        assertEquals(expectedNonStriker, finalState.currentNonStrikerId)
    }

    // Individual parameterized test cases across runsRan 0..3 x 2 batters x 2 ends x last ball (32 tests)
    @Test fun runOut_r0_striker_strikerEnd_midOver() = executeRunOutCase(0, "player_1", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r0_striker_strikerEnd_lastBall() = executeRunOutCase(0, "player_1", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r0_striker_bowlerEnd_midOver() = executeRunOutCase(0, "player_1", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r0_striker_bowlerEnd_lastBall() = executeRunOutCase(0, "player_1", PitchEnd.NON_STRIKER_END, true)
    @Test fun runOut_r0_nonStriker_strikerEnd_midOver() = executeRunOutCase(0, "player_2", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r0_nonStriker_strikerEnd_lastBall() = executeRunOutCase(0, "player_2", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r0_nonStriker_bowlerEnd_midOver() = executeRunOutCase(0, "player_2", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r0_nonStriker_bowlerEnd_lastBall() = executeRunOutCase(0, "player_2", PitchEnd.NON_STRIKER_END, true)

    @Test fun runOut_r1_striker_bowlerEnd_midOver() = executeRunOutCase(1, "player_1", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r1_striker_bowlerEnd_lastBall() = executeRunOutCase(1, "player_1", PitchEnd.NON_STRIKER_END, true)
    @Test fun runOut_r1_striker_strikerEnd_midOver() = executeRunOutCase(1, "player_1", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r1_striker_strikerEnd_lastBall() = executeRunOutCase(1, "player_1", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r1_nonStriker_strikerEnd_midOver() = executeRunOutCase(1, "player_2", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r1_nonStriker_strikerEnd_lastBall() = executeRunOutCase(1, "player_2", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r1_nonStriker_bowlerEnd_midOver() = executeRunOutCase(1, "player_2", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r1_nonStriker_bowlerEnd_lastBall() = executeRunOutCase(1, "player_2", PitchEnd.NON_STRIKER_END, true)

    @Test fun runOut_r2_striker_strikerEnd_midOver() = executeRunOutCase(2, "player_1", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r2_striker_strikerEnd_lastBall() = executeRunOutCase(2, "player_1", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r2_striker_bowlerEnd_midOver() = executeRunOutCase(2, "player_1", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r2_striker_bowlerEnd_lastBall() = executeRunOutCase(2, "player_1", PitchEnd.NON_STRIKER_END, true)
    @Test fun runOut_r2_nonStriker_bowlerEnd_midOver() = executeRunOutCase(2, "player_2", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r2_nonStriker_bowlerEnd_lastBall() = executeRunOutCase(2, "player_2", PitchEnd.NON_STRIKER_END, true)
    @Test fun runOut_r2_nonStriker_strikerEnd_midOver() = executeRunOutCase(2, "player_2", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r2_nonStriker_strikerEnd_lastBall() = executeRunOutCase(2, "player_2", PitchEnd.STRIKER_END, true)

    @Test fun runOut_r3_striker_bowlerEnd_midOver() = executeRunOutCase(3, "player_1", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r3_striker_bowlerEnd_lastBall() = executeRunOutCase(3, "player_1", PitchEnd.NON_STRIKER_END, true)
    @Test fun runOut_r3_striker_strikerEnd_midOver() = executeRunOutCase(3, "player_1", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r3_striker_strikerEnd_lastBall() = executeRunOutCase(3, "player_1", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r3_nonStriker_strikerEnd_midOver() = executeRunOutCase(3, "player_2", PitchEnd.STRIKER_END, false)
    @Test fun runOut_r3_nonStriker_strikerEnd_lastBall() = executeRunOutCase(3, "player_2", PitchEnd.STRIKER_END, true)
    @Test fun runOut_r3_nonStriker_bowlerEnd_midOver() = executeRunOutCase(3, "player_2", PitchEnd.NON_STRIKER_END, false)
    @Test fun runOut_r3_nonStriker_bowlerEnd_lastBall() = executeRunOutCase(3, "player_2", PitchEnd.NON_STRIKER_END, true)

    // Striker run out at the bowler's end with 0 runs completed (running to opposite end and wicket put down there)
    @Test
    fun strikerRunOutAtBowlersEndWithZeroRuns() {
        val state = createInnings(lastBallOfOver = false)
        val delivery = MatchEvent.Delivery(
            id = "del_striker_bowler_end",
            sequenceNumber = 10L,
            timestampEpochMs = 2000L,
            outcome = DeliveryOutcome.Dot(),
            runsRan = 0,
            dismissal = DismissalDetails(
                dismissedBatterId = "player_1",
                type = WicketType.RUN_OUT,
                dismissedAtEnd = PitchEnd.NON_STRIKER_END // Broken at bowler's end
            )
        )
        val res = ScoringEngine.applyEvent(state, delivery, rules, battingTeam)
        assertTrue(res is ScoringResult.Success)
        val afterDel = res.value
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.NON_STRIKER_END), afterDel.pendingAction)

        val nbRes = ScoringEngine.applyEvent(
            afterDel,
            MatchEvent.NewBatter("nb_3", 11L, 2005L, "player_3"),
            rules,
            battingTeam
        )
        val finalState = (nbRes as ScoringResult.Success).value
        assertEquals("player_2", finalState.currentStrikerId)
        assertEquals("player_3", finalState.currentNonStrikerId)
    }

    // Outcome attribution table tests (team total, batter, bowler runs, extras, legal ball, ball faced)
    @Test
    fun attributionTable_dotBall() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.Dot())
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(0, state.currentRuns)
        assertEquals(0, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(0, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(0, state.extras.totalExtras)
        assertEquals(1, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_runsOffBat() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.Runs(4), runsRan = 0)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(4, state.currentRuns)
        assertEquals(4, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.fours)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(4, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(0, state.extras.totalExtras)
        assertEquals(1, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_sixOffBat() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.Runs(6), runsRan = 0)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(6, state.currentRuns)
        assertEquals(6, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.sixes)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(6, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(0, state.extras.totalExtras)
        assertEquals(1, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_wide() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.Wide(penaltyRuns = 1, byesOrOverthrows = 1), runsRan = 1)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(2, state.currentRuns)
        assertEquals(0, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(0, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(2, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(0, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(2, state.extras.wides)
        assertEquals(0, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_noBallWithBatRuns() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 2), runsRan = 2)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(3, state.currentRuns)
        assertEquals(2, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(3, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(0, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(1, state.extras.noBalls)
        assertEquals(0, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_byes() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.Bye(runs = 2), runsRan = 2)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(2, state.currentRuns)
        assertEquals(0, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(0, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(2, state.extras.byes)
        assertEquals(1, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_legByes() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery("d1", 10L, 1000L, DeliveryOutcome.LegBye(runs = 1), runsRan = 1)
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(1, state.currentRuns)
        assertEquals(0, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(0, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(1, state.extras.legByes)
        assertEquals(1, state.overState.legalBallCount)
    }

    @Test
    fun attributionTable_bowledWicket() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery(
            "d1", 10L, 1000L,
            DeliveryOutcome.Wicket(type = WicketType.BOWLED),
            dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)
        )
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(0, state.currentRuns)
        assertEquals(0, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(false, state.batterScorecards["player_1"]?.isNotOut)
        assertEquals(0, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(1, state.bowlerFigures["player_12"]?.wicketsTaken)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(1, state.wicketsFallen)
    }

    @Test
    fun attributionTable_runOutWicketNotCreditedToBowler() {
        var state = createInnings(false)
        val ev = MatchEvent.Delivery(
            "d1", 10L, 1000L,
            DeliveryOutcome.Runs(1),
            runsRan = 1,
            dismissal = DismissalDetails("player_1", WicketType.RUN_OUT, dismissedAtEnd = PitchEnd.NON_STRIKER_END)
        )
        state = (ScoringEngine.applyEvent(state, ev, rules, battingTeam) as ScoringResult.Success).value

        assertEquals(1, state.currentRuns)
        assertEquals(1, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.ballsFaced)
        assertEquals(1, state.bowlerFigures["player_12"]?.runsConceded)
        assertEquals(0, state.bowlerFigures["player_12"]?.wicketsTaken)
        assertEquals(1, state.bowlerFigures["player_12"]?.legalDeliveriesBowled)
        assertEquals(1, state.wicketsFallen)
    }

    // Configurable boundary values in MatchRules
    @Test
    fun configurableBoundaryValues_boxCricketValues() {
        val boxRules = MatchRules.BOX_CRICKET_5_BALLS.copy(
            fourBoundaryRuns = 4,
            sixBoundaryRuns = 8
        )
        var state = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("s", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"),
            boxRules
        )
        state = (ScoringEngine.applyEvent(state, MatchEvent.BowlerSelected("b", 2L, 1001L, "player_12"), boxRules, battingTeam) as ScoringResult.Success).value

        val eightDelivery = MatchEvent.Delivery("del_8", 3L, 1002L, DeliveryOutcome.Runs(8), runsRan = 0)
        state = (ScoringEngine.applyEvent(state, eightDelivery, boxRules, battingTeam) as ScoringResult.Success).value

        assertEquals(8, state.currentRuns)
        assertEquals(8, state.batterScorecards["player_1"]?.runsScored)
        assertEquals(1, state.batterScorecards["player_1"]?.sixes)
    }

    // Undo when last event is BowlerSelected or NewBatter
    @Test
    fun undoWhenLastEventIsBowlerSelectedOrNewBatter() {
        val events = mutableListOf<MatchEvent>(
            MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2")
        )
        // 1. Bowler selected as last event
        val bowlerEv = MatchEvent.BowlerSelected("b1", 2L, 1001L, "player_12")
        events.add(bowlerEv)

        var toVoid = ScoringEngine.computeEventsToVoidForUndo(events)
        assertEquals(listOf("b1"), toVoid)

        events.add(MatchEvent.EventVoided("v1", 3L, 1002L, targetEventId = "b1"))
        var state = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value
        assertNull(state.currentBowlerId)
        assertEquals(PendingAction.BowlerSelectionRequired, state.pendingAction)

        // 2. Add delivery causing wicket, then NewBatter as last event
        events.add(MatchEvent.BowlerSelected("b2", 4L, 1003L, "player_13"))
        events.add(
            MatchEvent.Delivery(
                "d_w", 5L, 1004L, DeliveryOutcome.Wicket(WicketType.BOWLED),
                dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)
            )
        )
        events.add(MatchEvent.NewBatter("nb_3", 6L, 1005L, "player_3"))

        // Undo target when NewBatter is last event
        toVoid = ScoringEngine.computeEventsToVoidForUndo(events)
        assertEquals(listOf("nb_3"), toVoid)

        events.add(MatchEvent.EventVoided("v2", 7L, 1006L, targetEventId = "nb_3"))
        state = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(1, state.wicketsFallen)
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), state.pendingAction)
    }

    // No eligible batter remaining and all out
    @Test
    fun allOutTriggeredWhenWicketsFallenReachesAllOutWickets() {
        val threePlayerRules = rules.copy(playersPerSide = 3, allOutWickets = 2)
        var state = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("s", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"),
            threePlayerRules
        )
        state = (ScoringEngine.applyEvent(state, MatchEvent.BowlerSelected("b", 2L, 1001L, "player_12"), threePlayerRules, battingTeam) as ScoringResult.Success).value

        // Wicket 1
        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("w1", 3L, 1002L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_1", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)),
            threePlayerRules,
            battingTeam
        ) as ScoringResult.Success).value
        assertEquals(1, state.wicketsFallen)
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), state.pendingAction)

        // New batter enters (player_3)
        state = (ScoringEngine.applyEvent(state, MatchEvent.NewBatter("nb3", 4L, 1003L, "player_3"), threePlayerRules, battingTeam) as ScoringResult.Success).value

        // Wicket 2 -> Reaches allOutWickets = 2 -> Innings ends immediately as ALL_OUT
        state = (ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery("w2", 5L, 1004L, DeliveryOutcome.Wicket(WicketType.BOWLED), dismissal = DismissalDetails("player_3", WicketType.BOWLED, dismissedAtEnd = PitchEnd.STRIKER_END)),
            threePlayerRules,
            battingTeam
        ) as ScoringResult.Success).value

        assertEquals(2, state.wicketsFallen)
        assertTrue(state.isInningsComplete)
        assertEquals(InningsEndReason.ALL_OUT, state.completionReason)
        assertEquals(PendingAction.None, state.pendingAction)
    }
}
