package com.inspien.eai.repository;

import com.inspien.eai.domain.Shipment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentRepository extends JpaRepository<Shipment, Shipment.Key> {

    List<Shipment> findByApplicantKeyOrderByShipmentId(String applicantKey);
}
