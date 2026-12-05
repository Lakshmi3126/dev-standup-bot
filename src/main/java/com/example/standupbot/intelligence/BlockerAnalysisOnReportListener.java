package com.example.standupbot.intelligence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BlockerAnalysisOnReportListener {
    private static final Logger log = LoggerFactory.getLogger(BlockerAnalysisOnReportListener.class);
    private final BlockerIntelligenceService intelligence;

    public BlockerAnalysisOnReportListener(BlockerIntelligenceService intelligence) {
        this.intelligence = intelligence;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void analyzeReportedBlocker(BlockerReportedEvent event) {
        try {
            intelligence.analyze(event.blockerId());
        } catch (RuntimeException e) {
            // A provider failure must not roll back an already accepted standup/blocker.
            log.warn("Could not analyze newly reported blocker {}", event.blockerId(), e);
        }
    }
}
