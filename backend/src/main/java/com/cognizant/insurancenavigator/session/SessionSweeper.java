package com.cognizant.insurancenavigator.session;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SessionSweeper {

    private final SessionStore sessionStore;

    @Scheduled(fixedDelay = 5 * 60 * 1000L)
    public void sweep() {
        sessionStore.sweepExpired();
    }
}
