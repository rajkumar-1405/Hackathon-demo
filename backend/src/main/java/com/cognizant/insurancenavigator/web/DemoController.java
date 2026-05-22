package com.cognizant.insurancenavigator.web;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/demo")
@Profile("!production")
public class DemoController {

    @GetMapping("/sample-ids")
    public Map<String, Object> sampleIds() {
        return Map.of("sampleIds", List.of(
                Map.of("memberId", "MID-ACTIVE-001",
                        "description", "HDFC Ergo Optima Secure — Active, ₹5,00,000 (5 lakh) sum insured"),
                Map.of("memberId", "MID-NEAR-002",
                        "description", "Star Family Health Optima — expires in 14 days"),
                Map.of("memberId", "MID-EXPIRED-003",
                        "description", "Niva Bupa ReAssure — expired 21 days ago")
        ));
    }
}
