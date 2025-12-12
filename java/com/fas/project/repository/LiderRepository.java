package com.fas.project.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.fas.project.model.Lider;

@Repository
public interface LiderRepository extends JpaRepository<Lider, Integer> {
}

