package com.inspien.eai.repository;

import com.inspien.eai.domain.Shipment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** SHIPMENT_TB (carrier DB, see ShipmentDbConfig). */
public interface ShipmentRepository extends JpaRepository<Shipment, Shipment.Key> {

    /** All shipments of one applicant, oldest first. */
    List<Shipment> findByApplicantKeyOrderByShipmentId(String applicantKey);
}
