package com.example.crs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Office;

@Repository
public interface OfficeRepository extends JpaRepository<Office, Long> {

    @Query("select o.officeId from Office o where o.officeId is not null order by o.officeId")
    List<Long> findAllOfficeIds();
    Optional<Office> findByOfficeCode(String officeCode);
    boolean existsByOfficeCode(String officeCode);

    Optional<Office> findByTrn(String trn);
    boolean existsByTrn(String trn);

    Optional<Office> findByFacilityId(String facilityId);
    boolean existsByFacilityId(String facilityId);

    Optional<Office> findByDhpId(String dhpId);
    boolean existsByDhpId(String dhpId);
}

