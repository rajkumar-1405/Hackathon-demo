package com.cognizant.insurancenavigator.domain.repository;

import com.cognizant.insurancenavigator.domain.Policy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PolicyRepository extends JpaRepository<Policy, String> {
}
