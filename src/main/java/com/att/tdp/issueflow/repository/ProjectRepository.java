package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // Spring Data derives WHERE deleted = false — used by all normal list/get operations
    List<Project> findByDeletedFalse();

    // Used exclusively by the ADMIN-only GET /projects/deleted endpoint
    List<Project> findByDeletedTrue();
}
