package com.cognizant.insurancenavigator.domain.repository;

import com.cognizant.insurancenavigator.domain.Plan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PlanRepository extends JpaRepository<Plan, Long> {
}
