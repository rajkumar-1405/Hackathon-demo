package com.cognizant.insurancenavigator.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "PLAN")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "PLAN_NAME", length = 128, nullable = false)
    private String planName;

    @Column(name = "INSURER", length = 64, nullable = false)
    private String insurer;

    @Column(name = "ANNUAL_PREMIUM_INR", nullable = false)
    private long annualPremiumInr;

    @Column(name = "SUM_INSURED_INR", nullable = false)
    private long sumInsuredInr;

    @Column(name = "FAMILY_FLOATER", nullable = false)
    private boolean familyFloater;

    @Column(name = "MIN_FAMILY_SIZE", nullable = false)
    private int minFamilySize;

    @Column(name = "MAX_FAMILY_SIZE", nullable = false)
    private int maxFamilySize;

    @Column(name = "MIN_INCOME_BRACKET", length = 16, nullable = false)
    private String minIncomeBracket;

    @Column(name = "STRONG_FOR_JSON", length = 256, nullable = false)
    private String strongForJson;

    @Column(name = "KEY_FEATURES_JSON", length = 1024, nullable = false)
    private String keyFeaturesJson;

    @Column(name = "WAITING_PERIOD_SUMMARY", length = 256, nullable = false)
    private String waitingPeriodSummary;
}
