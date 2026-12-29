package uk.org.openseizuredetector;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import uk.org.openseizuredetector.openseizuredetector.alg.AlgorithmResult;
import uk.org.openseizuredetector.openseizuredetector.alg.VotingStrategy;
import uk.org.openseizuredetector.openseizuredetector.data.AlarmState;

public class VotingStrategyTest {

    @Test
    public void testAnyVotingStrategy() {
        VotingStrategy strategy = new VotingStrategy(VotingStrategy.Strategy.ANY_ALARM);
        List<AlgorithmResult> results = new ArrayList<>();
        results.add(new AlgorithmResult("OSD", AlarmState.OK, 1.0f, 1.0f));
        results.add(new AlgorithmResult("HR", AlarmState.OK, 1.0f, 1.0f));
        assertEquals(AlarmState.OK, strategy.vote(results, results.size()));

        results.get(0).update("OSD", AlarmState.ALARM, 1.0f, 1.0f);
        assertEquals(AlarmState.ALARM, strategy.vote(results, results.size()));
    }

    @Test
    public void testMajorityVotingStrategy() {
        VotingStrategy strategy = new VotingStrategy(VotingStrategy.Strategy.MAJORITY_VOTE);
        List<AlgorithmResult> results = new ArrayList<>();
        results.add(new AlgorithmResult("OSD", AlarmState.ALARM, 1.0f, 1.0f));
        results.add(new AlgorithmResult("HR", AlarmState.ALARM, 1.0f, 1.0f));
        results.add(new AlgorithmResult("ML", AlarmState.OK, 1.0f, 1.0f));
        assertEquals(AlarmState.ALARM, strategy.vote(results, results.size()));

        results.get(1).update("HR", AlarmState.OK, 1.0f, 1.0f);
        assertEquals(AlarmState.OK, strategy.vote(results, results.size()));
    }

    @Test
    public void testNullAndEmpty() {
        VotingStrategy strategy = new VotingStrategy(VotingStrategy.Strategy.ANY_ALARM);
        assertEquals(AlarmState.OK, strategy.vote(null, 0));
        assertEquals(AlarmState.OK, strategy.vote(new ArrayList<AlgorithmResult>(), 0));
    }
}
