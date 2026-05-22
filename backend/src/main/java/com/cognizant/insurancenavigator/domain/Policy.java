package com.cognizant.insurancenavigator.domain;

import com.cognizant.insurancenavigator.safety.PhiAware;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "POLICY")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Policy {

    @Id
    @Column(name = "MEMBER_ID", length = 32)
    @PhiAware
    private String memberId;

    @Column(name = "PLAN_NAME", length = 128, nullable = false)
    private String planName;

    @Column(name = "INSURER", length = 64, nullable = false)
    private String insurer;

    @Column(name = "SUM_INSURED_INR", nullable = false)
    private long sumInsuredInr;

    @Column(name = "VALIDITY_START", nullable = false)
    private LocalDate validityStart;

    @Column(name = "VALIDITY_END", nullable = false)
    private LocalDate validityEnd;

    @Column(name = "PREMIUM_INR", nullable = false)
    private long premiumInr;

    @Column(name = "NETWORK_HOSPITALS_COUNT", nullable = false)
    private int networkHospitalsCount;

    @Column(name = "COVERED_CATEGORIES_JSON", length = 512, nullable = false)
    private String coveredCategoriesJson;

    @Column(name = "GRACE_PERIOD_DAYS", nullable = false)
    private int gracePeriodDays;

    @Column(name = "RENEWAL_PORTAL_URL", length = 256, nullable = false)
    private String renewalPortalUrl;

    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    @JoinColumn(name = "MEMBER_ID", referencedColumnName = "MEMBER_ID")
    @Builder.Default
    private List<CoverageItem> coverageItems = new ArrayList<>();

    @Transient
    public PolicyStatus statusAsOf(LocalDate today) {
        return PolicyStatus.of(validityEnd, today);
    }
}
