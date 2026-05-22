package com.cognizant.insurancenavigator.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "COVERAGE_ITEM",
        indexes = @Index(name = "IDX_COVERAGE_MEMBER", columnList = "MEMBER_ID"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoverageItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "MEMBER_ID", length = 32, nullable = false)
    private String memberId;

    @Column(name = "TREATMENT", length = 128, nullable = false)
    private String treatment;

    @Column(name = "TREATMENT_ALIASES_JSON", length = 512)
    private String treatmentAliasesJson;

    @Column(name = "COVERED", nullable = false)
    private boolean covered;

    @Column(name = "SUB_LIMIT_INR")
    private Long subLimitInr;

    @Column(name = "PRE_AUTH_REQUIRED", nullable = false)
    private boolean preAuthRequired;

    @Column(name = "PRE_AUTH_LEAD_HOURS")
    private Integer preAuthLeadHours;

    @Column(name = "WAITING_PERIOD_MONTHS", nullable = false)
    private int waitingPeriodMonths;

    @Column(name = "NETWORK_ONLY", nullable = false)
    private boolean networkOnly;

    @Column(name = "IN_NETWORK_NOTE", length = 256)
    private String inNetworkNote;

    @Column(name = "OUT_OF_NETWORK_NOTE", length = 256)
    private String outOfNetworkNote;
}
