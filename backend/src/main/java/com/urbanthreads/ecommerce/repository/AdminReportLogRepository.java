package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.AdminReportLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdminReportLogRepository extends JpaRepository<AdminReportLog, Long> {
    List<AdminReportLog> findTop50ByOrderByCreatedAtDesc();
}
